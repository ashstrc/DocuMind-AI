package com.documind.ai

import android.app.ActivityManager
import android.os.Bundle
import android.os.StatFs
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("privacy", MODE_PRIVATE) }
    private var locked by mutableStateOf(false)
    private var authenticating = false
    private var vaultReady by mutableStateOf(false)
    private var vaultError by mutableStateOf("")
    private var message by mutableStateOf("")
    private val keyguard by lazy { getSystemService(android.app.KeyguardManager::class.java) }
    private fun applyProtection() {
        if (locked || prefs.getBoolean("screenshots", false)) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }
    private fun authenticate(enabling: Boolean = false) {
        if (authenticating) return
        if (!keyguard.isDeviceSecure) { message = "Set a device PIN or screen lock first."; return }
        authenticating = true
        val prompt = android.hardware.biometrics.BiometricPrompt.Builder(this)
            .setTitle(if (enabling) "Enable app lock" else "Unlock DocuMind")
            .setDeviceCredentialAllowed(true).build()
        prompt.authenticate(android.os.CancellationSignal(), mainExecutor,
            object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) {
                    authenticating = false
                    if (enabling) prefs.edit().putBoolean("lock", true).apply()
                    locked = false; message = ""; applyProtection()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    authenticating = false; message = errString.toString()
                }
            })
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locked = prefs.getBoolean("lock", false)
        applyProtection()
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        setContent {
            LaunchedEffect(locked) {
                if(!locked && !vaultReady) {
                    try { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { DocumentVault.migrateAll(applicationContext) }; vaultReady=true }
                    catch(e:Exception) { vaultError=e.message ?: "Vault migration failed" }
                }
            }
            if (locked) MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement=Arrangement.Center) {
                        Text("DocuMind is locked", style=MaterialTheme.typography.headlineMedium)
                        Text(message)
                        Button(onClick={authenticate()}) { Text("Unlock") }
                    }
                }
            } else if(!vaultReady) MaterialTheme {
                Surface(Modifier.fillMaxSize()) { Column(Modifier.padding(24.dp)) {
                    Text(if(vaultError.isBlank()) "Preparing encrypted document vault…" else "Vault migration stopped: $vaultError. Restart to retry. Do not clear app data.")
                    if(vaultError.isBlank()) LinearProgressIndicator()
                } }
            } else Workspace(manager, filesDir.absolutePath, this)
        }
    }
    override fun onStop() {
        super.onStop()
        if (!authenticating && prefs.getBoolean("lock", false)) { locked = true; applyProtection() }
    }
    @Composable fun PrivacySettings() {
        var screenshots by remember { mutableStateOf(prefs.getBoolean("screenshots", false)) }
        var enabled by remember { mutableStateOf(prefs.getBoolean("lock", false)) }
        LaunchedEffect(Unit) { while(true) { enabled = prefs.getBoolean("lock", false); kotlinx.coroutines.delay(300) } }
        Text("Privacy & Security", style=MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
            Text("Screenshot protection"); Switch(checked=screenshots,onCheckedChange={ screenshots=it; prefs.edit().putBoolean("screenshots",it).apply(); applyProtection() })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
            Text("App lock"); Switch(checked=enabled,onCheckedChange={ if(it) authenticate(true) else { prefs.edit().putBoolean("lock",false).apply(); enabled=false } })
        }
        Text("Locks when the app goes into the background. Uses device authentication.")
        if(message.isNotBlank()) Text(message)
        if(enabled) OutlinedButton(onClick={locked=true;applyProtection()}) { Text("Lock now") }
    }
}

@Composable
fun Workspace(manager: ActivityManager, path: String, activity: MainActivity) {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var workspace by rememberSaveable { mutableStateOf("default") }
    var chat by rememberSaveable { mutableStateOf("default") }
    var page by rememberSaveable { mutableStateOf("Home") }
    val appearance = remember { context.getSharedPreferences("appearance", Context.MODE_PRIVATE) }
    var theme by rememberSaveable { mutableStateOf(appearance.getString("theme", "System") ?: "System") }
    var refresh by remember { mutableIntStateOf(0) }
    val memory = remember(refresh) { ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) } }
    val disk = remember(refresh) { StatFs(path).availableBytes }
    val dark = if (theme == "System") isSystemInDarkTheme() else theme == "Dark"
    val colors = if (dark) darkColorScheme(primary=Color(0xFF5EEAD4), onPrimary=Color(0xFF00382F), background=Color(0xFF0B1220), surface=Color(0xFF111C2D), surfaceVariant=Color(0xFF223247), onSurfaceVariant=Color(0xFFBECBDD), secondaryContainer=Color(0xFF19483F), onSecondaryContainer=Color(0xFFB5F5E7)) else lightColorScheme(primary=Color(0xFF087F75), onPrimary=Color.White, background=Color(0xFFF5F8FA), surface=Color.White, surfaceVariant=Color(0xFFE3ECEF), onSurfaceVariant=Color(0xFF41555F), secondaryContainer=Color(0xFFCBEEE7), onSecondaryContainer=Color(0xFF08463D))
    MaterialTheme(colorScheme=colors) {
        Scaffold(containerColor=colors.background, bottomBar={ NavigationBar(containerColor=colors.surface, tonalElevation=0.dp) { listOf("Home","Docs","Chat","Models","Settings").forEach { item -> NavigationBarItem(selected=page==item,onClick={page=item},icon={NavGlyph(item)},label={Text(item, fontSize=11.sp)}) } } }) { padding ->
            key(page) { Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp, vertical=16.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                    Surface(shape=RoundedCornerShape(12.dp), color=colors.secondaryContainer) { Box(Modifier.padding(10.dp)) { NavGlyph("Docs") } }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Text("DocuMind", fontWeight=FontWeight.Bold, fontSize=22.sp); Text("LOCAL DOCUMENT INTELLIGENCE", fontSize=9.sp, letterSpacing=1.sp, color=colors.onSurfaceVariant) }
                    Text("5.8", style=MaterialTheme.typography.labelMedium, color=colors.primary)
                }
                HorizontalDivider(color=colors.surfaceVariant)
                Text(when(page){"Home"->"Your workspace";"Docs"->"Document library";"Chat"->"Ask your documents";"Models"->"AI models";else->"Settings"},style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                if(page=="Docs" || page=="Chat") Surface(shape=RoundedCornerShape(12.dp),color=colors.secondaryContainer) { Text("Workspace: ${WorkspaceStore.name(context,workspace)}" + if(page=="Chat") " · ${WorkspaceStore.chatName(context,workspace,chat)}" else "", Modifier.padding(12.dp), color=colors.onSecondaryContainer, style=MaterialTheme.typography.labelLarge) }
                when(page) {
                    "Home" -> {
                        Card(Modifier.fillMaxWidth(), shape=RoundedCornerShape(24.dp), colors=CardDefaults.cardColors(containerColor=Color(0xFF102E38),contentColor=Color.White)) {
                            Column(Modifier.padding(22.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                Text("PRIVATE BY DESIGN",color=Color(0xFF5EEAD4),style=MaterialTheme.typography.labelMedium,letterSpacing=2.sp)
                                Text("Your documents.\nYour intelligence.",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                                Text("Scan, search and ask questions locally. No cloud required for core features.",color=Color(0xFFD0E5E7))
                                Button(onClick={page="Chat"},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF5EEAD4),contentColor=Color(0xFF00382F))) { Text("Ask your documents") }
                            }
                        }
                        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick={page="Docs"},modifier=Modifier.weight(1f)) { Text("Scan / import") }
                            OutlinedButton(onClick={page="Models"},modifier=Modifier.weight(1f)) { Text("AI models") }
                        }
                        WorkspacePicker(context,workspace,chat,{workspace=it;chat="default"},{chat=it})
                        Text("Device status",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.weight(1f)) { Info("Available RAM", "${memory.availMem / 1048576} MiB") }
                            Box(Modifier.weight(1f)) { Info("Free storage", "${disk / 1073741824} GiB") }
                        }
                        TextButton(onClick={refresh++}) { Text("Refresh diagnostics") }
                    }
                    "Docs" -> key(workspace) { DocumentLibrary(workspace) }
                    "Chat" -> key(workspace,chat) { LiteSearch(workspace,chat) }
                    "Models" -> ModelPanel()
                    "Settings" -> {
                        activity.PrivacySettings()
                        Text("Appearance")
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("System","Light","Dark").forEach { option -> FilterChip(selected=theme==option,onClick={theme=option; appearance.edit().putString("theme",option).apply()},label={Text(option)}) } }
                        Info("Privacy", "Chat history is encrypted using Android Keystore. PDFs and extracted text use the document vault. Exported copies are not protected by the vault. Internet permission supports model downloads.")
                    }
                }
            } }
        }
    }
}
@Composable
fun Info(title: String, body: String) {
    Card(Modifier.fillMaxWidth(), shape=RoundedCornerShape(18.dp), colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) { Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(title,style=MaterialTheme.typography.titleMedium); Text(body,style=MaterialTheme.typography.bodyMedium) } }
}

@Composable private fun NavGlyph(item:String) {
    val ink=LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val u=size.width/24f
        fun line(x:Float,y:Float,a:Float,b:Float)=drawLine(ink,Offset(x*u,y*u),Offset(a*u,b*u),strokeWidth=1.8f*u,cap=StrokeCap.Round)
        when(item) {
            "Home" -> { line(3f,11f,12f,3f);line(12f,3f,21f,11f);line(5f,10f,5f,21f);line(5f,21f,19f,21f);line(19f,21f,19f,10f);line(10f,21f,10f,15f);line(10f,15f,14f,15f);line(14f,15f,14f,21f) }
            "Docs" -> { line(5f,3f,14f,3f);line(14f,3f,19f,8f);line(19f,8f,19f,21f);line(19f,21f,5f,21f);line(5f,21f,5f,3f);line(14f,3f,14f,8f);line(14f,8f,19f,8f);line(8f,12f,16f,12f);line(8f,16f,16f,16f) }
            "Chat" -> { line(3f,4f,21f,4f);line(21f,4f,21f,17f);line(21f,17f,9f,17f);line(9f,17f,3f,21f);line(3f,21f,3f,4f);line(7f,9f,17f,9f);line(7f,13f,14f,13f) }
            "Models" -> { line(6f,6f,18f,6f);line(18f,6f,18f,18f);line(18f,18f,6f,18f);line(6f,18f,6f,6f);for(i in listOf(9f,15f)){line(i,3f,i,6f);line(i,18f,i,21f);line(3f,i,6f,i);line(18f,i,21f,i)};drawCircle(ink,2f*u,Offset(12f*u,12f*u)) }
            else -> { for(i in listOf(6f,12f,18f)) {line(3f,i,21f,i)};drawCircle(ink,3f*u,Offset(8f*u,6f*u));drawCircle(ink,3f*u,Offset(16f*u,12f*u));drawCircle(ink,3f*u,Offset(10f*u,18f*u)) }
        }
    }
}
