package com.xos20.launcher.iosapps

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.InAppGlassScaffold
import org.json.JSONArray
import org.json.JSONObject

private data class IosChatBubble(
    val id: String,
    val text: String,
    val fromMe: Boolean,
    val isSms: Boolean,
    val timestamp: String
)

private data class IosMessageThread(
    val id: String,
    val contact: String,
    val initials: String,
    val phoneOrEmail: String,
    val unread: Boolean,
    val accentArgb: Long,
    val messages: List<IosChatBubble>
)

private object IosMessagesStore {
    private const val PREF = "xos_ios_messages_v1"
    private const val KEY = "threads_json"

    private fun seed(): List<IosMessageThread> = listOf(
        IosMessageThread(
            id = "t1",
            contact = "Emma Harper",
            initials = "EH",
            phoneOrEmail = "+1 555 0142",
            unread = true,
            accentArgb = 0xFF007AFF,
            messages = listOf(
                IosChatBubble("m1", "Are we still grabbing coffee at 4?", false, false, "2:14 PM"),
                IosChatBubble("m2", "Yes! Just wrapping up a build check.", true, false, "2:16 PM"),
                IosChatBubble("m3", "Awesome, see you downstairs!", false, false, "2:18 PM")
            )
        ),
        IosMessageThread(
            id = "t2",
            contact = "Design Studio",
            initials = "DS",
            phoneOrEmail = "+1 555 0199",
            unread = false,
            accentArgb = 0xFF5856D6,
            messages = listOf(
                IosChatBubble("m4", "Liquid Glass specs look razor sharp.", false, false, "11:05 AM"),
                IosChatBubble("m5", "Shipped the final specular polish pass.", true, false, "11:20 AM")
            )
        ),
        IosMessageThread(
            id = "t3",
            contact = "Carrier Alert",
            initials = "CA",
            phoneOrEmail = "88001",
            unread = false,
            accentArgb = 0xFF34C759,
            messages = listOf(
                IosChatBubble("m6", "5G Ultra Wideband active on your plan.", false, true, "Yesterday")
            )
        )
    )

    fun load(ctx: Context): List<IosMessageThread> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw.isNullOrBlank()) return seed()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val mArr = o.optJSONArray("messages") ?: JSONArray()
                    val msgs = buildList {
                        for (j in 0 until mArr.length()) {
                            val mo = mArr.getJSONObject(j)
                            add(
                                IosChatBubble(
                                    id = mo.getString("id"),
                                    text = mo.getString("text"),
                                    fromMe = mo.getBoolean("fromMe"),
                                    isSms = mo.optBoolean("isSms", false),
                                    timestamp = mo.optString("timestamp", "Now")
                                )
                            )
                        }
                    }
                    add(
                        IosMessageThread(
                            id = o.getString("id"),
                            contact = o.getString("contact"),
                            initials = o.getString("initials"),
                            phoneOrEmail = o.optString("phone", ""),
                            unread = o.optBoolean("unread", false),
                            accentArgb = o.optLong("accent", 0xFF007AFF),
                            messages = msgs
                        )
                    )
                }
            }.ifEmpty { seed() }
        }.getOrElse { seed() }
    }

    fun save(ctx: Context, list: List<IosMessageThread>) {
        val arr = JSONArray()
        list.forEach { t ->
            val mArr = JSONArray()
            t.messages.forEach { m ->
                mArr.put(JSONObject().apply {
                    put("id", m.id)
                    put("text", m.text)
                    put("fromMe", m.fromMe)
                    put("isSms", m.isSms)
                    put("timestamp", m.timestamp)
                })
            }
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("contact", t.contact)
                put("initials", t.initials)
                put("phone", t.phoneOrEmail)
                put("unread", t.unread)
                put("accent", t.accentArgb)
                put("messages", mArr)
            })
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

@Composable
fun XosMessagesApp(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val threads = remember { mutableStateListOf<IosMessageThread>().apply { addAll(IosMessagesStore.load(ctx)) } }
    var activeThreadId by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var composerText by remember { mutableStateOf("") }
    var sendViaSms by remember { mutableStateOf(false) }
    var showNewDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }

    BackHandler {
        if (activeThreadId != null) activeThreadId = null else onBack()
    }

    val activeThread = threads.firstOrNull { it.id == activeThreadId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_messages_root")
    ) {
        if (activeThread == null) {
            IosLiquidNavBar(
                title = "Messages",
                onBack = onBack,
                accentColor = IosAppPalette.SystemBlue,
                trailing = {
                    IosLiquidCapsuleButton(
                        label = "Compose",
                        icon = Icons.Rounded.Create,
                        onClick = { showNewDialog = true },
                        accentColor = IosAppPalette.SystemGreen,
                        primary = true,
                        modifier = Modifier.testTag("messages_new_btn")
                    )
                }
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search iMessage & SMS", color = IosAppPalette.LightTextSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = IosAppPalette.LightTextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            val filtered = threads.filter {
                search.isBlank() || it.contact.contains(search, true) ||
                    it.messages.any { m -> m.text.contains(search, true) }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { thread ->
                    val last = thread.messages.lastOrNull()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(IosAppPalette.LightCard)
                            .clickable {
                                val idx = threads.indexOfFirst { it.id == thread.id }
                                if (idx >= 0 && threads[idx].unread) {
                                    threads[idx] = threads[idx].copy(unread = false)
                                    IosMessagesStore.save(ctx, threads)
                                }
                                activeThreadId = thread.id
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (thread.unread) IosAppPalette.SystemBlue else Color.Transparent)
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color(thread.accentArgb)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(thread.initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    thread.contact,
                                    color = IosAppPalette.LightTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    last?.timestamp ?: "",
                                    color = IosAppPalette.LightTextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                last?.text ?: "No messages yet",
                                color = IosAppPalette.LightTextSecondary,
                                fontSize = 13.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            IosLiquidNavBar(
                title = activeThread.contact,
                backLabel = "Messages",
                onBack = { activeThreadId = null },
                accentColor = IosAppPalette.SystemBlue,
                trailing = {
                    IosLiquidCapsuleButton(
                        label = if (sendViaSms) "SMS" else "iMessage",
                        icon = Icons.Rounded.Sms,
                        onClick = { sendViaSms = !sendViaSms },
                        accentColor = if (sendViaSms) IosAppPalette.SystemGreen else IosAppPalette.SystemBlue,
                        primary = true
                    )
                }
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(IosAppPalette.LightCard)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(activeThread.messages, key = { it.id }) { bubble ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (bubble.fromMe) Arrangement.End else Arrangement.Start
                    ) {
                        val bg = when {
                            !bubble.fromMe -> Color(0xFFE9E9EB)
                            bubble.isSms -> IosAppPalette.SystemGreen
                            else -> IosAppPalette.SystemBlue
                        }
                        val fg = if (bubble.fromMe) Color.White else Color.Black
                        Column(
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(bg)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(bubble.text, color = fg, fontSize = 15.sp)
                            Text(
                                bubble.timestamp,
                                color = fg.copy(alpha = 0.65f),
                                fontSize = 10.5.sp,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IosAppPalette.LightGroupedBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = composerText,
                    onValueChange = { composerText = it },
                    placeholder = { Text(if (sendViaSms) "Text Message (SMS)" else "iMessage") },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (sendViaSms) IosAppPalette.SystemGreen else IosAppPalette.SystemBlue)
                        .clickable {
                            val trimmed = composerText.trim()
                            if (trimmed.isNotEmpty()) {
                                val nextBubble = IosChatBubble(
                                    id = "m_${System.currentTimeMillis()}",
                                    text = trimmed,
                                    fromMe = true,
                                    isSms = sendViaSms,
                                    timestamp = "Now"
                                )
                                val idx = threads.indexOfFirst { it.id == activeThread.id }
                                if (idx >= 0) {
                                    threads[idx] = threads[idx].copy(messages = threads[idx].messages + nextBubble)
                                    IosMessagesStore.save(ctx, threads)
                                }
                                if (sendViaSms && activeThread.phoneOrEmail.isNotBlank()) {
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${activeThread.phoneOrEmail}")).apply {
                                                putExtra("sms_body", trimmed)
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                }
                                composerText = ""
                            }
                        }
                        .testTag("messages_send_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    if (showNewDialog) {
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("New Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Recipient Name") }, singleLine = true)
                    OutlinedTextField(value = newPhone, onValueChange = { newPhone = it }, label = { Text("Phone or Apple ID") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        val id = "t_${System.currentTimeMillis()}"
                        val init = newName.trim().split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "M" }
                        val created = IosMessageThread(id, newName.trim(), init, newPhone.trim(), false, 0xFF007AFF, emptyList())
                        threads.add(0, created)
                        IosMessagesStore.save(ctx, threads)
                        activeThreadId = id
                        newName = ""; newPhone = ""; showNewDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewDialog = false }) { Text("Cancel") } }
        )
    }
}

private data class IosMailItem(
    val id: String,
    val sender: String,
    val subject: String,
    val preview: String,
    val mailbox: String,
    val time: String,
    val unread: Boolean,
    val flagged: Boolean
)

private object IosMailStore {
    private const val PREF = "xos_ios_mail_v1"
    private const val KEY = "mail_json"

    private fun seed(): List<IosMailItem> = listOf(
        IosMailItem("e1", "Apple Developer", "Welcome to Liquid Glass", "Explore specular rims, dynamic light dispersion, and fluid navigation.", "All Inboxes", "9:42 AM", true, true),
        IosMailItem("e2", "GitHub", "[XOS-20] Build verification passed", "All launcher unit tests and Compose compiler checks completed cleanly.", "VIP", "8:15 AM", true, false),
        IosMailItem("e3", "Cloud Drive", "Your weekly storage summary", "3.8 GB of 50 GB used across Photos, Mail, and Backup.", "All Inboxes", "Yesterday", false, false),
        IosMailItem("e4", "Travel Desk", "Flight Confirmation SFO -> NRT", "Gate B14 boarding begins at 11:25 AM.", "Flagged", "Mon", false, true)
    )

    fun load(ctx: Context): List<IosMailItem> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw.isNullOrBlank()) return seed()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        IosMailItem(
                            id = o.getString("id"),
                            sender = o.getString("sender"),
                            subject = o.getString("subject"),
                            preview = o.getString("preview"),
                            mailbox = o.optString("mailbox", "All Inboxes"),
                            time = o.optString("time", "Now"),
                            unread = o.optBoolean("unread", false),
                            flagged = o.optBoolean("flagged", false)
                        )
                    )
                }
            }.ifEmpty { seed() }
        }.getOrElse { seed() }
    }

    fun save(ctx: Context, list: List<IosMailItem>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id); put("sender", m.sender); put("subject", m.subject)
                put("preview", m.preview); put("mailbox", m.mailbox); put("time", m.time)
                put("unread", m.unread); put("flagged", m.flagged)
            })
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

@Composable
fun XosMailApp(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val emails = remember { mutableStateListOf<IosMailItem>().apply { addAll(IosMailStore.load(ctx)) } }
    var tabIndex by remember { mutableIntStateOf(0) }
    var selectedMail by remember { mutableStateOf<IosMailItem?>(null) }
    var showCompose by remember { mutableStateOf(false) }
    var toAddr by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    BackHandler {
        if (selectedMail != null) selectedMail = null else onBack()
    }

    val tabs = remember {
        listOf(
            IosTabSpec("inbox", "Inbox", Icons.Rounded.Inbox),
            IosTabSpec("vip", "VIP", Icons.Rounded.Star),
            IosTabSpec("flagged", "Flagged", Icons.Rounded.Flag),
            IosTabSpec("sent", "Sent", Icons.AutoMirrored.Rounded.Send)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_mail_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
            if (selectedMail == null) {
                IosLiquidNavBar(
                    title = tabs[tabIndex].label,
                    onBack = onBack,
                    trailing = {
                        IosLiquidCapsuleButton(
                            label = "Compose",
                            icon = Icons.Rounded.Edit,
                            onClick = { showCompose = true },
                            primary = true,
                            modifier = Modifier.testTag("mail_compose_btn")
                        )
                    }
                )
                val visible = emails.filter {
                    when (tabIndex) {
                        1 -> it.mailbox == "VIP"
                        2 -> it.flagged
                        3 -> it.mailbox == "Sent"
                        else -> it.mailbox != "Sent"
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visible, key = { it.id }) { mail ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(IosAppPalette.LightCard)
                                .clickable {
                                    val idx = emails.indexOfFirst { it.id == mail.id }
                                    if (idx >= 0 && emails[idx].unread) {
                                        emails[idx] = emails[idx].copy(unread = false)
                                        IosMailStore.save(ctx, emails)
                                    }
                                    selectedMail = mail.copy(unread = false)
                                }
                                .padding(14.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (mail.unread) {
                                    Box(Modifier.size(9.dp).clip(CircleShape).background(IosAppPalette.SystemBlue))
                                    Spacer(Modifier.width(7.dp))
                                }
                                Text(mail.sender, color = IosAppPalette.LightTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, modifier = Modifier.weight(1f))
                                if (mail.flagged) {
                                    Icon(Icons.Rounded.Flag, contentDescription = "Flagged", tint = IosAppPalette.SystemOrange, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(mail.time, color = IosAppPalette.LightTextSecondary, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(mail.subject, color = IosAppPalette.LightTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(mail.preview, color = IosAppPalette.LightTextSecondary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
                val m = selectedMail!!
                IosLiquidNavBar(
                    title = "Message",
                    backLabel = tabs[tabIndex].label,
                    onBack = { selectedMail = null },
                    trailing = {
                        IosLiquidCapsuleButton(
                            label = if (m.flagged) "Unflag" else "Flag",
                            icon = Icons.Rounded.Flag,
                            onClick = {
                                val idx = emails.indexOfFirst { it.id == m.id }
                                if (idx >= 0) {
                                    val next = emails[idx].copy(flagged = !emails[idx].flagged)
                                    emails[idx] = next
                                    selectedMail = next
                                    IosMailStore.save(ctx, emails)
                                }
                            },
                            accentColor = IosAppPalette.SystemOrange,
                            primary = false
                        )
                    }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(IosAppPalette.LightCard)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(m.subject, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = IosAppPalette.LightTextPrimary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("From: ${m.sender}", fontSize = 14.sp, color = IosAppPalette.SystemBlue, fontWeight = FontWeight.Medium)
                        Text(m.time, fontSize = 12.5.sp, color = IosAppPalette.LightTextSecondary)
                    }
                    HorizontalDivider(color = IosAppPalette.LightSeparator.copy(alpha = 0.45f))
                    Text(m.preview, fontSize = 15.5.sp, lineHeight = 23.sp, color = IosAppPalette.LightTextPrimary)
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IosLiquidCapsuleButton(
                            label = "Mark Unread",
                            icon = Icons.Rounded.MarkEmailRead,
                            onClick = {
                                val idx = emails.indexOfFirst { it.id == m.id }
                                if (idx >= 0) {
                                    emails[idx] = emails[idx].copy(unread = true)
                                    IosMailStore.save(ctx, emails)
                                    selectedMail = null
                                }
                            },
                            primary = false,
                            modifier = Modifier.weight(1f)
                        )
                        IosLiquidCapsuleButton(
                            label = "Delete",
                            icon = Icons.Rounded.Delete,
                            onClick = {
                                emails.removeAll { it.id == m.id }
                                IosMailStore.save(ctx, emails)
                                selectedMail = null
                            },
                            accentColor = IosAppPalette.SystemRed,
                            primary = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            }
        },
        overlay = {
            if (selectedMail == null) {
                IosLiquidBottomTabBar(
                    tabs = tabs,
                    selectedIndex = tabIndex,
                    onSelect = { tabIndex = it },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    )

    if (showCompose) {
        AlertDialog(
            onDismissRequest = { showCompose = false },
            title = { Text("New Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = toAddr, onValueChange = { toAddr = it }, label = { Text("To") }, singleLine = true)
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val sent = IosMailItem(
                        id = "e_${System.currentTimeMillis()}",
                        sender = toAddr.ifBlank { "Draft Recipient" },
                        subject = subject.ifBlank { "(No Subject)" },
                        preview = body.ifBlank { "Sent from XOS Mail" },
                        mailbox = "Sent",
                        time = "Now",
                        unread = false,
                        flagged = false
                    )
                    emails.add(0, sent)
                    IosMailStore.save(ctx, emails)
                    if (toAddr.contains("@")) {
                        runCatching {
                            ctx.startActivity(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$toAddr")).apply {
                                    putExtra(Intent.EXTRA_SUBJECT, subject)
                                    putExtra(Intent.EXTRA_TEXT, body)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    }
                    toAddr = ""; subject = ""; body = ""; showCompose = false
                }) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { showCompose = false }) { Text("Cancel") } }
        )
    }
}

private data class FaceTimeEntry(
    val id: String,
    val name: String,
    val subtitle: String,
    val date: String,
    val isVideo: Boolean
)

@Composable
fun XosFaceTimeApp(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var activeCallWith by remember { mutableStateOf<String?>(null) }
    var micMuted by remember { mutableStateOf(false) }
    var camOff by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(true) }
    var frontCam by remember { mutableStateOf(true) }

    val history = remember {
        mutableStateListOf(
            FaceTimeEntry("f1", "Emma Harper", "FaceTime Video • 14m", "Today", true),
            FaceTimeEntry("f2", "Noah Chen", "FaceTime Audio • 6m", "Yesterday", false),
            FaceTimeEntry("f3", "Family Group", "3 participants", "Mon", true)
        )
    }

    BackHandler {
        if (activeCallWith != null) activeCallWith = null else onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.DarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_facetime_root")
    ) {
        if (activeCallWith == null) {
            IosLiquidNavBar(
                title = "FaceTime",
                onBack = onBack,
                darkSurface = true,
                accentColor = IosAppPalette.SystemGreen
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(IosAppPalette.DarkCard)
                        .clickable {
                            val link = "https://facetime.apple.com/join#xos-${System.currentTimeMillis() % 10000}"
                            runCatching {
                                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Join my FaceTime call: $link")
                                }, "Share FaceTime Link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                            Toast.makeText(ctx, "FaceTime Link Created", Toast.LENGTH_SHORT).show()
                        }
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = "Create Link", tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("Create Link", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(IosAppPalette.SystemGreen)
                        .clickable {
                            runCatching { ToneGenerator(AudioManager.STREAM_VOICE_CALL, 50).startTone(ToneGenerator.TONE_SUP_RINGTONE, 300) }
                            activeCallWith = "New FaceTime"
                        }
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "New FaceTime", tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("New FaceTime", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }

            Text(
                "RECENTS",
                color = IosAppPalette.DarkTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(history, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(IosAppPalette.DarkCard)
                            .clickable { activeCallWith = item.name }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(IosAppPalette.DarkElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(item.name.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text("${item.subtitle} • ${item.date}", color = IosAppPalette.DarkTextSecondary, fontSize = 12.5.sp)
                        }
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Start FaceTime",
                            tint = IosAppPalette.SystemGreen,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1C2321), Color(0xFF0A0D0C))
                        )
                    )
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(92.dp).clip(CircleShape).background(IosAppPalette.SystemGreen.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(activeCallWith!!.take(2).uppercase(), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(activeCallWith!!, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(if (camOff) "Camera Paused • Connecting…" else if (frontCam) "Front Camera • HD Video" else "Rear Camera • HD Video", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 28.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        Triple(if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic, "Mic", micMuted) to { micMuted = !micMuted },
                        Triple(if (camOff) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam, "Camera", camOff) to { camOff = !camOff },
                        Triple(Icons.Rounded.Cameraswitch, "Flip", false) to { frontCam = !frontCam },
                        Triple(Icons.Rounded.VolumeUp, "Speaker", speakerOn) to { speakerOn = !speakerOn }
                    ).forEach { (meta, action) ->
                        val (icon, label, active) = meta
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.16f))
                                .clickable { action() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = label, tint = if (active) Color.Black else Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(IosAppPalette.SystemRed)
                            .clickable { activeCallWith = null },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "End Call", tint = Color.White)
                    }
                }
            }
        }
    }
}
