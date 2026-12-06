package uz.ios26.sms

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)
    private var isDefault by mutableStateOf(false)
    private var openAddress by mutableStateOf<String?>(null)
    private var openBody by mutableStateOf("")

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { tick++ }
    }
    private val perms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        clearNameCache()
        tick++
        askDefault()
    }
    private val role = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = isDefaultSms(this)
        tick++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        isDefault = isDefaultSms(this)
        contentResolver.registerContentObserver(Uri.parse("content://sms"), true, observer)
        setContent {
            SmsTheme {
                Root(
                    tick = tick,
                    isDefault = isDefault,
                    openAddress = openAddress,
                    openBody = openBody,
                    onConsumed = { openAddress = null; openBody = "" },
                    onAskDefault = { askDefault(force = true) }
                )
            }
        }
        val need = mutableListOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = need.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) askDefault() else perms.launch(missing.toTypedArray())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        isDefault = isDefaultSms(this)
        tick++
    }

    override fun onDestroy() {
        super.onDestroy()
        contentResolver.unregisterContentObserver(observer)
    }

    private fun handleIntent(i: Intent?) {
        if (i == null) return
        val extra = i.getStringExtra("address")
        if (!extra.isNullOrBlank()) { openAddress = extra; return }
        val data = i.data
        if (data != null && (data.scheme == "sms" || data.scheme == "smsto" || data.scheme == "mms" || data.scheme == "mmsto")) {
            val ssp = data.schemeSpecificPart ?: ""
            val addr = ssp.substringBefore('?').trim()
            if (addr.isNotEmpty()) {
                openAddress = addr
                openBody = i.getStringExtra("sms_body") ?: i.getStringExtra(Intent.EXTRA_TEXT) ?: ""
            }
        }
    }

    private fun askDefault(force: Boolean = false) {
        try {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_SMS) && !rm.isRoleHeld(RoleManager.ROLE_SMS)) {
                role.launch(rm.createRequestRoleIntent(RoleManager.ROLE_SMS))
            }
        } catch (_: Exception) { }
    }
}

private sealed class Screen {
    object List : Screen()
    object New : Screen()
    data class Thread(val threadId: Long, val address: String, val name: String, val prefill: String) : Screen()
}

@Composable
private fun Root(
    tick: Int,
    isDefault: Boolean,
    openAddress: String?,
    openBody: String,
    onConsumed: () -> Unit,
    onAskDefault: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf<Screen>(Screen.List) }
    var convs by remember { mutableStateOf(emptyList<Conv>()) }
    var contacts by remember { mutableStateOf(emptyList<Ct>()) }

    LaunchedEffect(tick) {
        convs = withContext(Dispatchers.IO) { loadConversations(ctx) }
        contacts = withContext(Dispatchers.IO) { loadContacts(ctx) }
    }
    LaunchedEffect(openAddress) {
        val a = openAddress ?: return@LaunchedEffect
        val tid = withContext(Dispatchers.IO) { threadIdFor(ctx, a) }
        val nm = withContext(Dispatchers.IO) { lookupName(ctx, a) } ?: a
        screen = Screen.Thread(tid, a, nm, openBody)
        onConsumed()
    }
    BackHandler(enabled = screen !is Screen.List) { screen = Screen.List }

    when (val s = screen) {
        is Screen.List -> ConversationsScreen(
            convs = convs,
            isDefault = isDefault,
            onBanner = onAskDefault,
            onOpen = { screen = Screen.Thread(it.threadId, it.address, it.name, "") },
            onNew = { screen = Screen.New },
            onDelete = { cv ->
                scope.launch {
                    withContext(Dispatchers.IO) { deleteThread(ctx, cv.threadId) }
                    convs = withContext(Dispatchers.IO) { loadConversations(ctx) }
                }
            }
        )
        is Screen.New -> NewMessageScreen(
            contacts = contacts,
            onBack = { screen = Screen.List },
            onPick = { name, address ->
                scope.launch {
                    val tid = withContext(Dispatchers.IO) { threadIdFor(ctx, address) }
                    screen = Screen.Thread(tid, address, name, "")
                }
            }
        )
        is Screen.Thread -> ThreadScreen(
            threadId = s.threadId,
            address = s.address,
            name = s.name,
            prefill = s.prefill,
            tick = tick,
            isDefault = isDefault,
            onBack = { screen = Screen.List }
        )
    }
}
