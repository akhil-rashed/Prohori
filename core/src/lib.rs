use std::ffi::c_void;
/// How hard the phone was moved between two accelerometer readings.
#[no_mangle]
pub extern "system" fn Java_com_akhil_prohori_Core_jolt(_e: *mut c_void, _c: *mut c_void, x: f32, y: f32, z: f32) -> f32 {
    (x * x + y * y + z * z).sqrt()
}
