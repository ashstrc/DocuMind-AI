#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
use std::io::Read as _; use tauri::Emitter as _;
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

#[tauri::command]
async fn native_model(mode:String, action:String, prompt:Option<String>, window:tauri::Window, request_id:Option<String>, import_path:Option<String>) -> Result<String,String> {
    tauri::async_runtime::spawn_blocking(move || {
        use std::process::{Command,Stdio};
        let root=std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("../..");
        let home=std::env::var("HOME").map_err(|e|e.to_string())?;
        let dir=std::path::Path::new(&home).join(".local/share/documind-ai/models");
        let size=match mode.as_str(){"Fast"=>"0.5b","Balanced"=>"1.5b","Quality"=>"3b",_=>return Err("Unknown model".into())};
        let name=format!("qwen2.5-{}-instruct-q4_k_m.gguf",size);
        let file=dir.join(&name);
        let valid=|| {use std::io::Read; let mut magic=[0;4]; std::fs::File::open(&file).and_then(|mut f|f.read_exact(&mut magic)).is_ok() && magic==*b"GGUF"};
        if action=="status" {return Ok(if valid(){"Installed"}else{"Not installed"}.into());}
        if action=="import" {
            let source=std::path::PathBuf::from(import_path.ok_or("Missing path")?);
            let mut input=std::fs::File::open(source).map_err(|e|e.to_string())?;
            let mut magic=[0;4]; input.read_exact(&mut magic).map_err(|e|e.to_string())?;
            if magic!=*b"GGUF" || input.metadata().map_err(|e|e.to_string())?.len()<100_000_000 {return Err("Invalid model file".into());}
            if valid(){return Err("Model already installed".into());}
            std::fs::create_dir_all(&dir).map_err(|e|e.to_string())?;
            let temp=dir.join(format!("{}.import",name));
            use std::io::Seek; input.rewind().map_err(|e|e.to_string())?;
            let mut dest=std::fs::OpenOptions::new().write(true).create_new(true).open(&temp).map_err(|e|e.to_string())?;
            let copied=std::io::copy(&mut input,&mut dest).and_then(|_|dest.sync_all()); drop(dest);
            if let Err(e)=copied {let _=std::fs::remove_file(&temp);return Err(e.to_string());}
            std::fs::hard_link(&temp,&file).map_err(|e|e.to_string())?; let _=std::fs::remove_file(temp);
            return Ok("Installed".into());
        }
        if action=="download" {
            static DOWNLOAD:std::sync::Mutex<()>=std::sync::Mutex::new(());
            let _guard=DOWNLOAD.try_lock().map_err(|_|"Another download is running")?;
            if valid(){return Ok("Installed".into());}
            std::fs::create_dir_all(&dir).map_err(|e|e.to_string())?;
            let temp=dir.join(format!("{}.part",name));
            let url=format!("https://huggingface.co/Qwen/Qwen2.5-{}-Instruct-GGUF/resolve/main/{}",size,name);
            let status=Command::new("curl").args(["-fL","--retry","3","-C","-","--max-time","3600","-o"]).arg(&temp).arg(url).status().map_err(|e|e.to_string())?;
            if !status.success(){return Err("Download failed; retry to resume".into());}
            let mut check=std::fs::File::open(&temp).map_err(|e|e.to_string())?; let mut magic=[0;4]; check.read_exact(&mut magic).map_err(|e|e.to_string())?;
            if magic!=*b"GGUF" || check.metadata().map_err(|e|e.to_string())?.len()<100_000_000 {return Err("Downloaded file failed basic GGUF validation".into());}
            std::fs::hard_link(&temp,&file).map_err(|e|e.to_string())?; let _=std::fs::remove_file(temp);
            return if valid(){Ok("Installed".into())}else{Err("Invalid GGUF".into())};
        }
        if action!="generate" || !valid(){return Err("Install a model first".into());}
        static GENERATE:std::sync::Mutex<()>=std::sync::Mutex::new(());
        let _guard=GENERATE.try_lock().map_err(|_|"Generation already running")?;
        let prompt=prompt.ok_or("Missing prompt")?;
        if prompt.len()>12000{return Err("Prompt too large".into());}
        let id=request_id.ok_or("Missing request ID")?;
        let start=std::time::Instant::now();
        let mut child=Command::new(root.join("desktop/native-build/bin/llama-cli")).arg("-m").arg(file).arg("-p").arg(prompt).args(["-n","192","-t","6","-c","4096","--temp","0.1","--no-display-prompt","-no-cnv"]).stdin(Stdio::null()).stderr(Stdio::inherit()).stdout(Stdio::piped()).spawn().map_err(|e|e.to_string())?;
        let mut stdout=child.stdout.take().ok_or("Missing stdout")?;
        {let mut slot=NATIVE_CHILD.lock().map_err(|_|"Lock failed")?; *slot=Some((id.clone(),child));}
        let mut bytes=Vec::new(); let mut buf=[0u8;1024];
        loop {match stdout.read(&mut buf){Ok(0)=>break,Ok(n)=>{bytes.extend_from_slice(&buf[..n]);let _=window.emit("native-stream",(&id,String::from_utf8_lossy(&bytes).to_string()));},Err(_)=>break}}
        let mut child=NATIVE_CHILD.lock().map_err(|_|"Lock failed")?.take().ok_or("Missing child")?.1;
        let status=child.wait().map_err(|e|e.to_string())?;
        if !status.success(){return Err("Generation stopped or failed".into());}
        let _=window.emit("native-timing",(&id,start.elapsed().as_millis() as u64));
        String::from_utf8(bytes).map_err(|e|e.to_string())
    }).await.map_err(|e|e.to_string())?
}
static NATIVE_CHILD:std::sync::Mutex<Option<(String,std::process::Child)>>=std::sync::Mutex::new(None);
#[tauri::command]
fn native_stop(request_id:String)->Result<(),String>{let mut slot=NATIVE_CHILD.lock().map_err(|_|"Lock failed")?;if let Some((id,child))=slot.as_mut(){if *id==request_id{child.kill().map_err(|e|e.to_string())?;}} Ok(())}
fn main() { use tauri::{Manager, Emitter}; tauri::Builder::default().manage(Dropped::default()).on_window_event(|window,event| {
    if let tauri::WindowEvent::DragDrop(tauri::DragDropEvent::Drop { paths, .. }) = event {
        let paths: Vec<_> = paths.iter().take(10).cloned().collect();
        if let Ok(mut allowed) = window.state::<Dropped>().0.lock() { *allowed = paths.clone(); }
        let _ = window.emit("documind-drop", paths);
    }
}).invoke_handler(tauri::generate_handler![diagnostics,read_dropped,retrieve_local,native_model,native_stop]).run(tauri::generate_context!()).expect("desktop startup failed"); }
