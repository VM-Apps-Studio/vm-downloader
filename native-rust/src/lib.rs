use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use librqbit::{AddTorrent, AddTorrentOptions, AddTorrentResponse, DhtSessionConfig, ManagedTorrent, Session, SessionOptions, SessionPersistenceConfig, TorrentStatsState};
use once_cell::sync::Lazy;
use parking_lot::Mutex;
use serde::Serialize;
use std::collections::HashMap;
use std::path::PathBuf;
use std::sync::atomic::{AtomicI64, Ordering};
use std::sync::Arc;
use tokio::runtime::Runtime;

static RUNTIME: Lazy<Runtime> = Lazy::new(|| {
    tokio::runtime::Builder::new_multi_thread()
        .worker_threads(2)
        .enable_all()
        .build()
        .expect("Failed to create Tokio runtime for VM Torrent Core")
});

static SESSION: Lazy<Mutex<Option<(Arc<Session>, String)>>> = Lazy::new(|| Mutex::new(None));
static TORRENTS: Lazy<Mutex<HashMap<i64, (usize, Arc<ManagedTorrent>)>>> = Lazy::new(|| Mutex::new(HashMap::new()));
static NEXT_ID: AtomicI64 = AtomicI64::new(1);

#[derive(Serialize)]
struct StartResult {
    ok: bool,
    id: i64,
    name: String,
    error: String,
}

#[derive(Serialize)]
struct StatusSnapshot {
    found: bool,
    state: String,
    name: String,
    #[serde(rename = "progressBytes")]
    progress_bytes: u64,
    #[serde(rename = "totalBytes")]
    total_bytes: u64,
    #[serde(rename = "speedBps")]
    speed_bps: u64,
    peers: u64,
    error: String,
}

fn to_jstring(env: &mut JNIEnv, s: &str) -> jstring {
    env.new_string(s)
        .map(|j| j.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn parse_magnet_name(magnet: &str) -> String {
    if let Some(after) = magnet.split("dn=").nth(1) {
        let raw = after.split('&').next().unwrap_or("torrent-download");
        let decoded = raw.replace('+', " ");
        if !decoded.trim().is_empty() {
            return decoded;
        }
    }
    "torrent-download".to_string()
}

fn get_or_init_session(output_dir: &str) -> Result<Arc<Session>, String> {
    {
        let guard = SESSION.lock();
        if let Some((ref sess, ref dir)) = *guard {
            if dir == output_dir {
                return Ok(sess.clone());
            }
        }
    }
    let dir_path = PathBuf::from(output_dir);
    let _ = std::fs::create_dir_all(&dir_path);
    let state_dir = dir_path.join(".vm_rqbit_state");
    let _ = std::fs::create_dir_all(&state_dir);
    let sess = RUNTIME
        .block_on(async {
            let mut opts = SessionOptions::default();
            opts.fastresume = true;
            opts.persistence = Some(SessionPersistenceConfig::Json {
                folder: Some(state_dir),
            });
            opts.dht = Some(DhtSessionConfig {
                bootstrap_addrs: None,
                port: None,
                persistence: None,
            });
            Session::new_with_opts(dir_path, opts).await
        })
        .map_err(|e| format!("Session init failed: {e}"))?;
    let mut guard = SESSION.lock();
    *guard = Some((sess.clone(), output_dir.to_string()));
    Ok(sess)
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeEngineVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    to_jstring(&mut env, "VM Rust Core v2.6.0 (librqbit 9.1.0 · arm64-v8a)")
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeParseMagnetName(
    mut env: JNIEnv,
    _class: JClass,
    magnet: JString,
) -> jstring {
    let input: String = env.get_string(&magnet).map(|s| s.into()).unwrap_or_default();
    to_jstring(&mut env, &parse_magnet_name(&input))
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeIsAdBlocked(
    _env: JNIEnv,
    _class: JClass,
    _url: JString,
) -> jboolean {
    JNI_FALSE
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeStartTorrent(
    mut env: JNIEnv,
    _class: JClass,
    magnet_j: JString,
    out_dir_j: JString,
) -> jstring {
    let magnet: String = env.get_string(&magnet_j).map(|s| s.into()).unwrap_or_default();
    let out_dir: String = env.get_string(&out_dir_j).map(|s| s.into()).unwrap_or_default();
    let fallback_name = parse_magnet_name(&magnet);

    let session = match get_or_init_session(&out_dir) {
        Ok(s) => s,
        Err(e) => {
            let json = serde_json::to_string(&StartResult { ok: false, id: -1, name: fallback_name, error: e }).unwrap_or_default();
            return to_jstring(&mut env, &json);
        }
    };

    let source = magnet.trim();
    let is_remote = source.starts_with("magnet:")
        || source.starts_with("http://")
        || source.starts_with("https://");

    let add_res = if is_remote {
        RUNTIME.block_on(async {
            let mut opts = AddTorrentOptions::default();
            opts.overwrite = true;
            session.add_torrent(AddTorrent::from_url(source), Some(opts)).await
        })
    } else {
        match std::fs::read(source) {
            Ok(bytes) => RUNTIME.block_on(async {
                let mut opts = AddTorrentOptions::default();
                opts.overwrite = true;
                session.add_torrent(AddTorrent::from_bytes(bytes), Some(opts)).await
            }),
            Err(e) => {
                let json = serde_json::to_string(&StartResult {
                    ok: false,
                    id: -1,
                    name: fallback_name,
                    error: format!("Could not read .torrent file: {}", e),
                })
                .unwrap_or_default();
                return to_jstring(&mut env, &json);
            }
        }
    };

    match add_res {
        Ok(AddTorrentResponse::Added(rqbit_id, handle))
        | Ok(AddTorrentResponse::AlreadyManaged(rqbit_id, handle)) => {
            let id = NEXT_ID.fetch_add(1, Ordering::Relaxed);
            let name = handle.name().unwrap_or(fallback_name);
            TORRENTS.lock().insert(id, (rqbit_id, handle));
            let json = serde_json::to_string(&StartResult { ok: true, id, name, error: String::new() }).unwrap_or_default();
            to_jstring(&mut env, &json)
        }
        Ok(AddTorrentResponse::ListOnly(_)) => {
            let json = serde_json::to_string(&StartResult { ok: false, id: -1, name: fallback_name, error: "List-only response".into() }).unwrap_or_default();
            to_jstring(&mut env, &json)
        }
        Err(e) => {
            let json = serde_json::to_string(&StartResult { ok: false, id: -1, name: fallback_name, error: format!("{e}") }).unwrap_or_default();
            to_jstring(&mut env, &json)
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeTorrentStatus(
    mut env: JNIEnv,
    _class: JClass,
    id: jlong,
) -> jstring {
    let entry = TORRENTS.lock().get(&id).map(|(_, h)| h.clone());
    let snap = match entry {
        None => StatusSnapshot {
            found: false,
            state: "MISSING".into(),
            name: String::new(),
            progress_bytes: 0,
            total_bytes: 0,
            speed_bps: 0,
            peers: 0,
            error: String::new(),
        },
        Some(handle) => {
            let st = handle.stats();
            let state_str = if st.finished {
                "FINISHED"
            } else {
                match st.state {
                    TorrentStatsState::Initializing { .. } => "INITIALIZING",
                    TorrentStatsState::Live => "DOWNLOADING",
                    TorrentStatsState::Paused => "PAUSED",
                    TorrentStatsState::Error => "ERROR",
                }
            };
            let (speed_bps, peers) = match st.live {
                Some(live) => {
                    let mbps = live.download_speed.mbps;
                    let bps = (mbps * 1_000_000.0 / 8.0).max(0.0) as u64;
                    let p = live.snapshot.peer_stats.live as u64;
                    (bps, p)
                }
                None => (0, 0),
            };
            StatusSnapshot {
                found: true,
                state: state_str.into(),
                name: handle.name().unwrap_or_default(),
                progress_bytes: st.progress_bytes,
                total_bytes: st.total_bytes,
                speed_bps,
                peers,
                error: st.error.unwrap_or_default(),
            }
        }
    };
    let json = serde_json::to_string(&snap).unwrap_or_default();
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativePauseTorrent(
    _env: JNIEnv,
    _class: JClass,
    id: jlong,
) -> jboolean {
    let pair = {
        let sess = SESSION.lock().as_ref().map(|(s, _)| s.clone());
        let handle = TORRENTS.lock().get(&id).map(|(_, h)| h.clone());
        sess.zip(handle)
    };
    if let Some((sess, handle)) = pair {
        let ok = RUNTIME.block_on(async { sess.pause(&handle).await }).is_ok();
        return if ok { JNI_TRUE } else { JNI_FALSE };
    }
    JNI_FALSE
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeResumeTorrent(
    _env: JNIEnv,
    _class: JClass,
    id: jlong,
) -> jboolean {
    let pair = {
        let sess = SESSION.lock().as_ref().map(|(s, _)| s.clone());
        let handle = TORRENTS.lock().get(&id).map(|(_, h)| h.clone());
        sess.zip(handle)
    };
    if let Some((sess, handle)) = pair {
        let ok = RUNTIME.block_on(async { sess.unpause(&handle).await }).is_ok();
        return if ok { JNI_TRUE } else { JNI_FALSE };
    }
    JNI_FALSE
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeRemoveTorrent(
    _env: JNIEnv,
    _class: JClass,
    id: jlong,
    delete_files: jboolean,
) -> jboolean {
    let rqbit_id = TORRENTS.lock().remove(&id).map(|(rid, _)| rid);
    let sess = SESSION.lock().as_ref().map(|(s, _)| s.clone());
    if let (Some(s), Some(rid)) = (sess, rqbit_id) {
        let del = delete_files == JNI_TRUE;
        let ok = RUNTIME
            .block_on(async { s.delete(librqbit::api::TorrentIdOrHash::Id(rid), del).await })
            .is_ok();
        return if ok { JNI_TRUE } else { JNI_FALSE };
    }
    JNI_FALSE
}
