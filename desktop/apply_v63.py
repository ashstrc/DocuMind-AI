from pathlib import Path
p=Path('src-tauri/src/main.rs');s=p.read_text();assert 'diagnostics,read_dropped,retrieve_local' in s and 'fn native_model' not in s
code=r'''
#[tauri::command]
async fn native_model(mode:String, action:String, prompt:Option<String>) -> Result<String,String> {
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
        if action=="download" {
            static DOWNLOAD:std::sync::Mutex<()>=std::sync::Mutex::new(());
            let _guard=DOWNLOAD.try_lock().map_err(|_|"Another download is running")?;
            if valid(){return Ok("Installed".into());}
            std::fs::create_dir_all(&dir).map_err(|e|e.to_string())?;
            let temp=dir.join(format!("{}.part",name));
            let url=format!("https://huggingface.co/Qwen/Qwen2.5-{}-Instruct-GGUF/resolve/main/{}",size,name);
            let status=Command::new("curl").args(["-fL","--retry","3","-C","-","--max-time","3600","-o"]).arg(&temp).arg(url).status().map_err(|e|e.to_string())?;
            if !status.success(){return Err("Download failed; retry to resume".into());}
            std::fs::rename(temp,&file).map_err(|e|e.to_string())?;
            return if valid(){Ok("Installed".into())}else{Err("Invalid GGUF".into())};
        }
        if action!="generate" || !valid(){return Err("Install a model first".into());}
        static GENERATE:std::sync::Mutex<()>=std::sync::Mutex::new(());
        let _guard=GENERATE.try_lock().map_err(|_|"Generation already running")?;
        let prompt=prompt.ok_or("Missing prompt")?;
        if prompt.len()>12000{return Err("Prompt too large".into());}
        let out=Command::new(root.join("desktop/native-build/bin/llama-cli")).arg("-m").arg(file).arg("-p").arg(prompt).args(["-n","192","-t","6","-c","4096","--temp","0.1","--no-display-prompt","-no-cnv"]).stdin(Stdio::null()).stderr(Stdio::inherit()).output().map_err(|e|e.to_string())?;
        if !out.status.success(){return Err("Native generation failed".into());}
        String::from_utf8(out.stdout).map_err(|e|e.to_string())
    }).await.map_err(|e|e.to_string())?
}
'''
p.write_text(s.replace('fn main() {',code+'fn main() {').replace('diagnostics,read_dropped,retrieve_local','diagnostics,read_dropped,retrieve_local,native_model'))
for f in ['package.json','src-tauri/Cargo.toml','src-tauri/tauri.conf.json']:
 p=Path(f);p.write_text(p.read_text().replace('6.2.0','6.3.0'))
p=Path('.gitignore');s=p.read_text();p.write_text(s+'\n/native-build/\n')
