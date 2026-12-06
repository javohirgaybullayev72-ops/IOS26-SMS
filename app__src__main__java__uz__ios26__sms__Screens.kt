package uz.ios26.sms

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun sameDay(a: Long, b: Long): Boolean {
    val x = Calendar.getInstance().apply { timeInMillis = a }
    val y = Calendar.getInstance().apply { timeInMillis = b }
    return x.get(Calendar.YEAR) == y.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)
}

private fun listDate(t: Long): String {
    val now = System.currentTimeMillis()
    return when {
        sameDay(t, now) -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))
        sameDay(t, now - 86_400_000L) -> "Kecha"
        now - t < 6 * 86_400_000L -> SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(t))
        else -> SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(Date(t))
    }
}

private fun headerDate(t: Long): String {
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))
    return when {
        sameDay(t, System.currentTimeMillis()) -> "Bugun $time"
        sameDay(t, System.currentTimeMillis() - 86_400_000L) -> "Kecha $time"
        else -> SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(t))
    }
}

@Composable
private fun CircleIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(p.field).clickable(onClick = onClick),
        Alignment.Center
    ) { Icon(icon, null, tint = Blue, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun SearchField(q: String, hint: String, onChange: (String) -> Unit) {
    val p = LocalPal.current
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().height(40.dp)
            .clip(RoundedCornerShape(20.dp)).background(p.field).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, null, tint = p.sub, modifier = Modifier.size(20.dp))
        Box(Modifier.padding(start = 8.dp).weight(1f)) {
            if (q.isEmpty()) Text(hint, color = p.sub, fontSize = 17.sp)
            BasicTextField(
                q, onChange, singleLine = true,
                textStyle = TextStyle(color = p.text, fontSize = 17.sp),
                cursorBrush = SolidColor(Blue), modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/* ---------------- Suhbatlar ro'yxati ---------------- */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationsScreen(
    convs: List<Conv>,
    isDefault: Boolean,
    onBanner: () -> Unit,
    onOpen: (Conv) -> Unit,
    onNew: () -> Unit,
    onDelete: (Conv) -> Unit
) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Conv?>(null) }
    val list = if (q.isBlank()) convs else convs.filter {
        it.name.contains(q, true) || it.address.contains(q) || it.snippet.contains(q, true)
    }

    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Xabarlar", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = p.text, modifier = Modifier.weight(1f))
            CircleIconButton(Icons.Filled.Edit, onNew)
        }
        if (!isDefault) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp)).background(Blue.copy(alpha = 0.15f))
                    .clickable { onBanner() }.padding(14.dp)
            ) {
                Text("SMS ni birlamchi ilova qilish (xabarlarni saqlash va qabul qilish uchun)", color = Blue, fontSize = 14.sp)
            }
        }
        SearchField(q, "Qidirish") { q = it }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (list.isEmpty()) {
                item {
                    Text(
                        if (convs.isEmpty()) "Xabarlar yo'q yoki ruxsat berilmagan" else "Hech narsa topilmadi",
                        color = p.sub, modifier = Modifier.padding(32.dp)
                    )
                }
            }
            items(list, key = { it.threadId }) { cv ->
                Column {
                    Row(
                        Modifier.fillMaxWidth().combinedClickable(
                            onClick = { onOpen(cv) },
                            onLongClick = { if (isDefault) toDelete = cv else Toast.makeText(ctx, "O'chirish uchun SMS ni birlamchi ilova qiling", Toast.LENGTH_SHORT).show() }
                        ).padding(end = 16.dp, top = 9.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(20.dp), Alignment.Center) {
                            if (cv.unread > 0) Box(Modifier.size(11.dp).clip(CircleShape).background(Blue))
                        }
                        Avatar(cv.name, 50.dp)
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    cv.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.text,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                                )
                                Text(listDate(cv.date), fontSize = 14.sp, color = p.sub, modifier = Modifier.padding(start = 8.dp))
                            }
                            Text(
                                cv.snippet, fontSize = 15.sp, color = p.sub, maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(start = 82.dp).height(0.5.dp).background(p.line))
                }
            }
        }
    }

    toDelete?.let { cv ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Suhbatni o'chirish") },
            text = { Text(cv.name + " bilan barcha xabarlar o'chiriladi.") },
            confirmButton = { TextButton(onClick = { toDelete = null; onDelete(cv) }) { Text("O'chirish", color = Red) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Bekor") } }
        )
    }
}

/* ---------------- Yozishmalar ---------------- */
private sealed class Row2 {
    data class Header(val text: String) : Row2()
    data class Bubble(val m: Msg) : Row2()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ThreadScreen(
    threadId: Long,
    address: String,
    name: String,
    prefill: String,
    tick: Int,
    isDefault: Boolean,
    onBack: () -> Unit
) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tid by remember { mutableLongStateOf(threadId) }
    var msgs by remember { mutableStateOf(emptyList<Msg>()) }
    val pending = remember { mutableStateListOf<Msg>() }
    var text by remember { mutableStateOf(prefill) }
    val listState = rememberLazyListState()

    LaunchedEffect(tid, tick) {
        withContext(Dispatchers.IO) {
            msgs = loadThread(ctx, tid)
            markThreadRead(ctx, tid)
        }
        if (isDefault) pending.clear()
    }

    val all = msgs + pending
    val rows = remember(all) {
        val out = ArrayList<Row2>()
        var prev = 0L
        for (m in all) {
            if (prev == 0L || m.date - prev > 3_600_000L) out.add(Row2.Header(headerDate(m.date)))
            out.add(Row2.Bubble(m))
            prev = m.date
        }
        out
    }
    LaunchedEffect(rows.size) { if (rows.isNotEmpty()) listState.scrollToItem(rows.size - 1) }

    fun send() {
        val body = text.trim()
        if (body.isEmpty()) return
        text = ""
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                var id = tid
                if (id <= 0) id = threadIdFor(ctx, address)
                val r = sendSms(ctx, address, body, id)
                if (id > 0 && id != tid) tid = id
                r
            }
            if (!ok) Toast.makeText(ctx, "Yuborib bo'lmadi (SMS ruxsatini tekshiring)", Toast.LENGTH_LONG).show()
            else if (!isDefault) pending.add(Msg(-1, body, System.currentTimeMillis(), true, false))
        }
    }

    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(Icons.Filled.ArrowBack, onBack)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(name, 40.dp)
                Text(name, fontSize = 12.sp, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            CircleIconButton(Icons.Filled.Call) {
                ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", address, null)))
            }
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.line))

        LazyColumn(
            state = listState, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            items(rows.size) { i ->
                when (val r = rows[i]) {
                    is Row2.Header -> Text(
                        r.text, fontSize = 12.sp, color = p.sub, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    )
                    is Row2.Bubble -> {
                        val m = r.m
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.outgoing) Alignment.End else Alignment.Start) {
                            Box(
                                Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(20.dp))
                                    .background(if (m.outgoing) Blue else p.inBubble)
                                    .combinedClickable(onClick = {}, onLongClick = {
                                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("sms", m.body))
                                        Toast.makeText(ctx, "Nusxalandi", Toast.LENGTH_SHORT).show()
                                    })
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(m.body, fontSize = 17.sp, color = if (m.outgoing) Color.White else p.text)
                            }
                            if (m.failed) Text("Yuborilmadi", fontSize = 12.sp, color = Red, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(p.field)
                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    if (text.isEmpty()) Text("SMS xabar", color = p.sub, fontSize = 17.sp)
                    BasicTextField(
                        text, { text = it },
                        maxLines = 6,
                        textStyle = TextStyle(color = p.text, fontSize = 17.sp),
                        cursorBrush = SolidColor(Blue), modifier = Modifier.fillMaxWidth()
                    )
                }
                val active = text.isNotBlank()
                Box(
                    Modifier.padding(start = 6.dp).size(32.dp).clip(CircleShape)
                        .background(if (active) Blue else p.sub.copy(alpha = 0.4f))
                        .clickable(enabled = active) { send() },
                    Alignment.Center
                ) { Icon(Icons.Filled.ArrowUpward, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

/* ---------------- Yangi xabar ---------------- */
@Composable
fun NewMessageScreen(contacts: List<Ct>, onBack: () -> Unit, onPick: (name: String, address: String) -> Unit) {
    val p = LocalPal.current
    var to by remember { mutableStateOf("") }
    val list = if (to.isBlank()) contacts else contacts.filter {
        it.name.contains(to, true) || (digitsOf(to).isNotEmpty() && digitsOf(it.number).contains(digitsOf(to)))
    }
    val typedNumber = to.isNotBlank() && to.all { it.isDigit() || it == '+' || it == ' ' || it == '-' } && digitsOf(to).length >= 3

    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Bekor", color = Blue, fontSize = 17.sp, modifier = Modifier.clickable { onBack() }.padding(end = 12.dp))
            Text("Yangi xabar", color = p.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Spacer(Modifier.size(48.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Kimga:", color = p.sub, fontSize = 17.sp)
            Box(Modifier.padding(start = 10.dp).weight(1f)) {
                if (to.isEmpty()) Text("ism yoki raqam", color = p.sub, fontSize = 17.sp)
                BasicTextField(
                    to, { to = it }, singleLine = true,
                    textStyle = TextStyle(color = p.text, fontSize = 17.sp),
                    cursorBrush = SolidColor(Blue),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.line))
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (typedNumber) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(to.trim(), to.trim()) }.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(to, 44.dp)
                        Text("Yozish: " + to.trim(), color = Blue, fontSize = 17.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            items(list.size) { i ->
                val ct = list[i]
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(ct.name, ct.number) }.padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(ct.name, 44.dp)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(ct.name, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Text(ct.number, color = p.sub, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
