package uz.ios26.sms

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(
    convs: List<Conv>,
    isDefault: Boolean,
    onBanner: () -> Unit,
    onOpen: (Conv) -> Unit,
    onNew: () -> Unit,
    onDelete: (Conv) -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("SMS") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onNew) {
                Text("+")
            }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
        ) {
            if (!isDefault) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Standart SMS ilovasi emas",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onBanner) {
                            Text("Sozlash")
                        }
                    }
                }
            }

            if (convs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Xabarlar yo'q")
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(convs, key = { it.threadId }) { cv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(cv) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cv.name.ifBlank { cv.address },
                                    fontWeight = if (cv.unread > 0) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = cv.snippet,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (cv.unread > 0) {
                                Text(
                                    text = "(${cv.unread})",
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            TextButton(onClick = { onDelete(cv) }) {
                                Text("O'chirish")
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMessageScreen(
    contacts: List<Ct>,
    onBack: () -> Unit,
    onPick: (String, String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, contacts) {
        if (query.isBlank()) contacts
        else contacts.filter {
            it.name.contains(query, ignoreCase = true) || it.number.contains(query, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Yangi xabar") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Orqaga") }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Raqam yoki ism") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (query.isNotBlank()) {
                Button(
                    onClick = { onPick(query.trim(), query.trim()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Text("Shu raqamga yozish: ${query.trim()}")
                }
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filtered) { ct ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(ct.name, ct.number) }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        Text(text = ct.name, fontWeight = FontWeight.SemiBold)
                        Text(text = ct.number, style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf(emptyList<Msg>()) }
    var text by remember(prefill) { mutableStateOf(prefill) }
    var localTick by remember { mutableStateOf(0) }

    LaunchedEffect(threadId, tick, localTick) {
        if (threadId > 0) {
            withContext(Dispatchers.IO) { markThreadRead(ctx, threadId) }
            messages = withContext(Dispatchers.IO) { loadThread(ctx, threadId) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = name.ifBlank { address }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (name.isNotBlank() && name != address) {
                            Text(text = address, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Orqaga") }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                items(messages, key = { it.id }) { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = if (m.outgoing) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (m.outgoing) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = m.body,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Xabar yozing...") },
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val body = text.trim()
                        if (body.isNotEmpty()) {
                            text = ""
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    sendSms(ctx, address, body, threadId)
                                }
                                localTick++
                            }
                        }
                    }
                ) {
                    Text("Yuborish")
                }
            }
        }
    }
}
