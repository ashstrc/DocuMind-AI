from pathlib import Path
p=Path('src-tauri/src/main.rs'); s=p.read_text(); assert 'fn native_model(' in s and 'fn native_stop(' not in s
s=s.replace('prompt:Option<String>)','prompt:Option<String>, window:tauri::Window, request_id:Option<String>, import_path:Option<String>)',1)
s=s.replace('use std::process::{Command,Stdio};','use std::process::{Command,Stdio}; use tauri::Emitter; use std::io::Read;',1)
s=s.replace('if action=="download" {','''if action=="import" {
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
        if action=="download" {''')
s=s.replace('std::fs::rename(temp,&file).map_err(|e|e.to_string())?;', '''let mut check=std::fs::File::open(&temp).map_err(|e|e.to_string())?; let mut magic=[0;4]; check.read_exact(&mut magic).map_err(|e|e.to_string())?;
            if magic!=*b"GGUF" || check.metadata().map_err(|e|e.to_string())?.len()<100_000_000 {return Err("Downloaded file failed basic GGUF validation".into());}
            std::fs::hard_link(&temp,&file).map_err(|e|e.to_string())?; let _=std::fs::remove_file(temp);''')
a=s.index('        let out=Command::new(root.join("desktop/native-build/bin/llama-cli"))'); b=s.index('\n    }).await',a)
s=s[:a]+'''        let id=request_id.ok_or("Missing request ID")?;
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
        String::from_utf8(bytes).map_err(|e|e.to_string())'''+s[b:]
s=s.replace('fn main() {','''static NATIVE_CHILD:std::sync::Mutex<Option<(String,std::process::Child)>>=std::sync::Mutex::new(None);
#[tauri::command]
fn native_stop(request_id:String)->Result<(),String>{let mut slot=NATIVE_CHILD.lock().map_err(|_|"Lock failed")?;if let Some((id,child))=slot.as_mut(){if *id==request_id{child.kill().map_err(|e|e.to_string())?;}} Ok(())}
fn main() {''').replace('retrieve_local,native_model','retrieve_local,native_model,native_stop')
p.write_text(s)
