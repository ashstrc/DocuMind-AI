#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
#[derive(serde::Serialize)]
struct Diagnostics { os: String, arch: String, threads: usize, session: String, memory_mib: Option<u64> }
#[tauri::command]
fn diagnostics() -> Diagnostics {
    let memory_mib = std::fs::read_to_string("/proc/meminfo").ok().and_then(|s| s.lines().find(|l| l.starts_with("MemTotal:")).and_then(|l| l.split_whitespace().nth(1)).and_then(|n| n.parse::<u64>().ok())).map(|n| n/1024);
    Diagnostics { os: std::env::consts::OS.into(), arch: std::env::consts::ARCH.into(), threads: std::thread::available_parallelism().map(|n| n.get()).unwrap_or(1), session: std::env::var("XDG_SESSION_TYPE").unwrap_or_else(|_| "unknown".into()), memory_mib }
}
#[derive(Default)]
struct Dropped(std::sync::Mutex<Vec<std::path::PathBuf>>);
#[tauri::command]
fn read_dropped(state: tauri::State<Dropped>, path: String) -> Result<Vec<u8>, String> {
    use std::io::Read;
    let p = std::path::PathBuf::from(path);
    let mut allowed = state.0.lock().map_err(|_| "Lock failed")?;
    let i = allowed.iter().position(|x| x == &p).ok_or("Unauthorized file")?;
    allowed.remove(i);
    drop(allowed);
    if !p.extension().and_then(|x| x.to_str()).is_some_and(|x| x.eq_ignore_ascii_case("pdf")) { return Err("PDF only".into()); }
    let f = std::fs::File::open(&p).map_err(|e| e.to_string())?;
    if !f.metadata().map_err(|e| e.to_string())?.is_file() { return Err("Regular files only".into()); }
    let mut bytes = Vec::new();
    f.take(20*1024*1024+1).read_to_end(&mut bytes).map_err(|e| e.to_string())?;
    if bytes.is_empty() || bytes.len()>20*1024*1024 { return Err("Maximum 20 MiB".into()); }
    Ok(bytes)
}
#[tauri::command]
async fn retrieve_local(request: String) -> Result<String,String> {
    tauri::async_runtime::spawn_blocking(move || {
        use std::io::Write;
        use std::process::{Command,Stdio};
        if request.len()>72*1024*1024 { return Err("Request too large".into()); }
        let root=std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("../..");
        let mut child=Command::new(root.join(".venv/bin/python")).arg(root.join("desktop/retrieve.py")).current_dir(&root).stdin(Stdio::piped()).stdout(Stdio::piped()).stderr(Stdio::inherit()).spawn().map_err(|e|e.to_string())?;
        let mut input=child.stdin.take().ok_or("Missing stdin")?;
        if let Err(e)=input.write_all(request.as_bytes()) { drop(input); let _=child.kill(); let _=child.wait(); return Err(e.to_string()); }
        drop(input);
        let out=child.wait_with_output().map_err(|e|e.to_string())?;
        if !out.status.success() { return Err("Local retrieval process failed; inspect terminal".into()); }
        String::from_utf8(out.stdout).map_err(|e|e.to_string())
    }).await.map_err(|e|e.to_string())?
}
fn main() { use tauri::{Manager, Emitter}; tauri::Builder::default().manage(Dropped::default()).on_window_event(|window,event| {
    if let tauri::WindowEvent::DragDrop(tauri::DragDropEvent::Drop { paths, .. }) = event {
        let paths: Vec<_> = paths.iter().take(10).cloned().collect();
        if let Ok(mut allowed) = window.state::<Dropped>().0.lock() { *allowed = paths.clone(); }
        let _ = window.emit("documind-drop", paths);
    }
}).invoke_handler(tauri::generate_handler![diagnostics,read_dropped,retrieve_local]).run(tauri::generate_context!()).expect("desktop startup failed"); }
