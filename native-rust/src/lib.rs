use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeEngineVersion(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let payload = r#"{"ok":true,"engine":"vm-core","version":"1.2.0"}"#;
    env.new_string(payload)
        .expect("Failed to allocate version string")
        .into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeParseMagnetName(
    mut env: JNIEnv,
    _class: JClass,
    magnet: JString,
) -> jstring {
    let input: String = env.get_string(&magnet).map(|s| s.into()).unwrap_or_default();
    let name = input
        .split('&')
        .find_map(|part| part.strip_prefix("dn="))
        .unwrap_or("magnet-transfer")
        .replace('+', " ");
    env.new_string(name)
        .expect("Failed to allocate magnet name")
        .into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_vmapps_downloader_engine_RustCoreBridge_nativeIsAdBlocked(
    mut env: JNIEnv,
    _class: JClass,
    url: JString,
) -> jboolean {
    let input: String = env.get_string(&url).map(|s| s.into()).unwrap_or_default();
    let blocked = [
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "popads.net",
        "taboola.com",
        "outbrain.com",
    ]
    .iter()
    .any(|d| input.contains(d));
    if blocked { JNI_TRUE } else { JNI_FALSE }
}
