#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
#[derive(serde::Serialize)]
struct Diagnostics { os: String, arch: String, threads: usize, session: String, memory_mib: Option<u64> }
#[tauri::command]
fn diagnostics() -> Diagnostics {
    let memory_mib = std::fs::read_to_string("/proc/meminfo").ok().and_then(|s| s.lines().find(|l| l.starts_with("MemTotal:")).and_then(|l| l.split_whitespace().nth(1)).and_then(|n| n.parse::<u64>().ok())).map(|n| n/1024);
    Diagnostics { os: std::env::consts::OS.into(), arch: std::env::consts::ARCH.into(), threads: std::thread::available_parallelism().map(|n| n.get()).unwrap_or(1), session: std::env::var("XDG_SESSION_TYPE").unwrap_or_else(|_| "unknown".into()), memory_mib }
}
fn main() { tauri::Builder::default().invoke_handler(tauri::generate_handler![diagnostics]).run(tauri::generate_context!()).expect("desktop startup failed"); }
