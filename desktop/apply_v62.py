from pathlib import Path
p=Path('src-tauri/src/main.rs');s=p.read_text()
assert 'diagnostics,read_dropped' in s and 'fn retrieve_local' not in s, 'Expected V6.1 native drop fix'
code='''#[tauri::command]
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
'''
p.write_text(s.replace('fn main() {',code+'fn main() {').replace('diagnostics,read_dropped','diagnostics,read_dropped,retrieve_local'))
for f in ['package.json','src-tauri/Cargo.toml','src-tauri/tauri.conf.json']:
    p=Path(f);p.write_text(p.read_text().replace('6.1.0','6.2.0'))
