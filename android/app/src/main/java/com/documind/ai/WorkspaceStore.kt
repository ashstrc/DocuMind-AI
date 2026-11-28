package com.documind.ai

import android.content.Context
import java.io.File
import java.util.UUID
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp

internal object WorkspaceStore {
    private fun valid(id:String):String { require(id=="default" || runCatching{UUID.fromString(id).toString()==id}.getOrDefault(false)); return id }
    private fun prefs(c:Context)=c.getSharedPreferences("workspace-v56",0)
    private fun root(c:Context,w:String)=File(c.filesDir,"workspaces/${valid(w)}").apply{mkdirs()}
    fun library(c:Context,w:String)= (if(w=="default") File(c.filesDir,"pdf-library") else File(root(c,w),"pdf-library")).apply{mkdirs()}
    fun chatFile(c:Context,w:String,ch:String):File { valid(w);valid(ch);return if(w=="default"&&ch=="default") File(c.filesDir,"chat-v56.enc") else File(root(c,w),"chat-$ch.enc") }
    fun name(c:Context,w:String)=prefs(c).getString("w:$w",null) ?: "Personal"
    fun chatName(c:Context,w:String,ch:String)=prefs(c).getString("c:$w:$ch",null) ?: "General"
    fun workspaces(c:Context)=listOf("default")+prefs(c).all.keys.filter{it.startsWith("w:")&&it!="w:default"}.map{it.removePrefix("w:")}.sorted()
    fun chats(c:Context,w:String)=listOf("default")+prefs(c).all.keys.filter{it.startsWith("c:$w:")&&it!="c:$w:default"}.map{it.removePrefix("c:$w:")}.sorted()
    fun add(c:Context,w:String?,name:String):String { val id=UUID.randomUUID().toString();rename(c,w,id,name);return id }
    fun rename(c:Context,w:String?,id:String,name:String){valid(id);if(w!=null)valid(w);require(name.isNotBlank());check(prefs(c).edit().putString(if(w==null) "w:$id" else "c:$w:$id",name.trim().take(60)).commit()) }
    fun deleteChat(c:Context,w:String,ch:String){ChatVault.clear(c,w,ch);if(ch!="default")check(prefs(c).edit().remove("c:$w:$ch").commit())}
}

@Composable internal fun WorkspacePicker(c:Context,w:String,ch:String,onWorkspace:(String)->Unit,onChat:(String)->Unit){
    var refresh by remember{mutableIntStateOf(0)}
    val workspaces=remember(refresh){WorkspaceStore.workspaces(c)}
    val chats=remember(refresh,w){WorkspaceStore.chats(c,w)}
    var action by remember{mutableStateOf("")};var draft by remember{mutableStateOf("")};var error by remember{mutableStateOf("")}
    Text("Workspaces",style=MaterialTheme.typography.titleLarge)
    workspaces.forEach{id->FilterChip(selected=w==id,onClick={onWorkspace(id)},label={Text(WorkspaceStore.name(c,id))})}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={draft="";action="New workspace"}){Text("New workspace")};TextButton(onClick={draft=WorkspaceStore.name(c,w);action="Rename workspace"}){Text("Rename")}}
    Text("Conversations",style=MaterialTheme.typography.titleMedium)
    chats.forEach{id->FilterChip(selected=ch==id,onClick={onChat(id)},label={Text(WorkspaceStore.chatName(c,w,id))})}
    Row{TextButton(onClick={draft="";action="New chat"}){Text("New chat")};TextButton(onClick={draft=WorkspaceStore.chatName(c,w,ch);action="Rename chat"}){Text("Rename")};TextButton(onClick={action="Delete chat"}){Text("Delete")}}
    if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
    if(action.isNotEmpty())AlertDialog(onDismissRequest={action=""},title={Text(action)},text={if(action=="Delete chat")Text("Delete this conversation's saved messages?") else OutlinedTextField(value=draft,onValueChange={draft=it.take(60)},label={Text("Name")})},confirmButton={TextButton(enabled=action=="Delete chat"||draft.isNotBlank(),onClick={try{when(action){"New workspace"->onWorkspace(WorkspaceStore.add(c,null,draft));"Rename workspace"->WorkspaceStore.rename(c,null,w,draft);"New chat"->onChat(WorkspaceStore.add(c,w,draft));"Rename chat"->WorkspaceStore.rename(c,w,ch,draft);"Delete chat"->{WorkspaceStore.deleteChat(c,w,ch);onChat("default")}};refresh++;error=""}catch(e:Exception){error=e.message?:"Operation failed"};action=""}){Text("Confirm")}},dismissButton={TextButton(onClick={action=""}){Text("Cancel")}})
}
