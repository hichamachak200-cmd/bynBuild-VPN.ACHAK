package com.achak.vpn.ui

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.achak.vpn.R
import com.achak.vpn.files.FileManager
import com.achak.vpn.vpn.AchakVpnService
import com.achak.vpn.vpn.VpnState
import com.achak.vpn.vpn.VpnStatus
import java.io.File

class MainActivity : ComponentActivity() {

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startTunnelService()
        } else {
            VpnState.set(VpnStatus.Error("permission_denied"))
        }
    }

    private lateinit var files: FileManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        files = FileManager(File(filesDir, "achak"))
        setContent {
            AchakTheme {
                AppRoot(files = files, onToggleVpn = { toggleVpn() })
            }
        }
    }

    private fun toggleVpn() {
        val current = VpnState.status.value
        if (current is VpnStatus.Connected || current is VpnStatus.Connecting) {
            startService(
                Intent(this, AchakVpnService::class.java)
                    .setAction(AchakVpnService.ACTION_STOP)
            )
            return
        }
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnPermission.launch(prepareIntent)
        } else {
            startTunnelService()
        }
    }

    private fun startTunnelService() {
        startService(
            Intent(this, AchakVpnService::class.java)
                .setAction(AchakVpnService.ACTION_START)
        )
    }
}

private enum class Screen { Home, Files }

@Composable
private fun AppRoot(files: FileManager, onToggleVpn: () -> Unit) {
    var screen by remember { mutableStateOf(Screen.Home) }
    when (screen) {
        Screen.Home -> HomeScreen(
            onToggleVpn = onToggleVpn,
            onOpenFiles = { screen = Screen.Files }
        )
        Screen.Files -> FilesScreen(
            fm = files,
            onBack = { screen = Screen.Home }
        )
    }
}

@Composable
private fun HomeScreen(onToggleVpn: () -> Unit, onOpenFiles: () -> Unit) {
    val status by VpnState.status.collectAsState()
    val connected = status is VpnStatus.Connected

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(16.dp))
            Text(text = statusText(status))
            Spacer(Modifier.height(24.dp))
            Button(onClick = onToggleVpn) {
                Text(
                    text = stringResource(
                        if (connected) R.string.disconnect else R.string.connect
                    )
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onOpenFiles) {
                Text(text = stringResource(R.string.open_file_manager))
            }
        }
    }
}

@Composable
private fun statusText(status: VpnStatus): String = when (status) {
    VpnStatus.Disconnected -> stringResource(R.string.status_disconnected)
    VpnStatus.Connecting -> stringResource(R.string.status_connecting)
    VpnStatus.Connected -> stringResource(R.string.status_connected)
    is VpnStatus.Error -> {
        val reason = when (status.reason) {
            "permission_denied" -> stringResource(R.string.err_permission)
            "engine_missing" -> stringResource(R.string.err_engine_missing)
            else -> status.reason
        }
        stringResource(R.string.status_error) + ": " + reason
    }
}
