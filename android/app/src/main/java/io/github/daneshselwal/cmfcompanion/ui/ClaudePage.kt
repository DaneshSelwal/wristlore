package io.github.daneshselwal.cmfcompanion.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.daneshselwal.cmfcompanion.ai.ClaudeLink
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Fact
import io.github.daneshselwal.wristlore.design.Say
import java.net.URL
import java.text.DateFormat
import java.util.Date

@Composable
fun ClaudePage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_VARIABLE") val v = ClaudeLink.version // recompose on changes
    val linked = ClaudeLink.isLinked(ctx)
    var busy by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Section {
            Say(
                "Claude reads your watch data through your own private connector. You sign in with Google, " +
                    "and only your account gets in. The app uploads daily totals, hourly averages and sleep after each sync. " +
                    "It never uploads raw samples or GPS.",
            )
            if (linked) {
                Fact("Status", "Linked")
                Fact("Server", ClaudeLink.server(ctx).removePrefix("https://"))
                val last = ClaudeLink.lastUpload(ctx)
                Fact("Last upload", if (last == 0L) "never" else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(last * 1000)))
                ClaudeLink.lastResult(ctx).takeIf { it.isNotEmpty() }?.let { Aside(it) }
                Aside("Uploads happen automatically after each sync.")
            }
        }

        if (linked) {
            Section("Add it in Claude") {
                Say("1. On claude.ai, open Settings, then Connectors, then Add custom connector.")
                Say("2. Name it \"CMF Watch\" and paste this URL:")
                Say(ClaudeLink.mcpUrl(ctx), color = Palette.Accent)
                QuietAction(onClick = { copy(ctx, ClaudeLink.mcpUrl(ctx)) }) { Text("Copy connector URL") }
                Say("3. Press Connect and sign in with the same Google account. Then ask Claude things like \"How did I sleep this week?\"")
                Aside("The connector also works in the Claude mobile app once it's added on claude.ai.")
            }
            Section {
                WordAction(onClick = { ClaudeLink.unlink(ctx) }) { Text("Unlink this phone") }
                Aside("Unlinking stops uploads. Data already on your connector stays there.")
            }
        } else {
            LinkPanel(ctx)
        }
    }
}

@Composable
private fun LinkPanel(ctx: Context) {
    var server by remember { mutableStateOf(ClaudeLink.server(ctx)) }
    var token by remember { mutableStateOf("") }
    var manual by remember { mutableStateOf(false) }
    Section("Link this phone") {
        Say("1. Enter your connector's address. See connector/README.md to set one up.")
        OutlinedTextField(
            value = server, onValueChange = { server = it }, singleLine = true, shape = RoundedCornerShape(16.dp),
            label = { Text("Connector address") },
            placeholder = { Text("cmf-claude-connector.you.workers.dev") },
            modifier = Modifier.fillMaxWidth(),
        )
        Say("2. Sign in with Google. The page sends you back here when it's done.")
        MainAction(
            onClick = {
                val s = ClaudeLink.saveServer(ctx, server)
                if (s == null) Toast.makeText(ctx, "Enter an https address", Toast.LENGTH_SHORT).show()
                else ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$s/link")))
            },
        ) { Text("Sign in with Google") }
        WordAction(onClick = { manual = !manual }) { Text(if (manual) "Hide" else "Paste a token instead") }
        if (manual) {
            OutlinedTextField(
                value = token, onValueChange = { token = it }, singleLine = true, shape = RoundedCornerShape(16.dp),
                label = { Text("Token (cmf_…)") }, modifier = Modifier.fillMaxWidth(),
            )
            Row {
                QuietAction(onClick = {
                    val ok = ClaudeLink.save(ctx, server, token)
                    Toast.makeText(ctx, if (ok) "Linked" else "Check the address and token", Toast.LENGTH_SHORT).show()
                }) { Text("Save") }
            }
        }
    }
}

private fun copy(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Connector URL", text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}
