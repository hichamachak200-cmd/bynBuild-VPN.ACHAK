package com.achak.vpn.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.achak.vpn.R
import com.achak.vpn.files.FileManager
import java.io.File

@Composable
fun FilesScreen(fm: FileManager, onBack: () -> Unit) {
    var path by remember { mutableStateOf(".") }
    var refresh by remember { mutableIntStateOf(0) }
    var openFile by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val target = openFile
    if (target != null) {
        EditorScreen(fm = fm, rel = target, onClose = {
            openFile = null
            refresh++
        })
        return
    }

    val listing = remember(path, refresh) { runCatching { fm.list(path) } }
    val entries = listing.getOrDefault(emptyList<File>())
    val listError = listing.exceptionOrNull()?.localizedMessage

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                if (path != ".") {
                    TextButton(onClick = { path = File(path).parent ?: "." }) {
                        Text(stringResource(R.string.up))
                    }
                }
            }
            Text(text = path, style = MaterialTheme.typography.labelLarge)

            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(stringResource(R.string.name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row {
                Button(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        val r = runCatching { fm.createFile(childPath(path, newName.trim())) }
                        error = r.exceptionOrNull()?.localizedMessage
                        if (r.isSuccess) {
                            newName = ""
                            refresh++
                        }
                    }
                ) { Text(stringResource(R.string.create_file)) }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        val r = runCatching { fm.createFolder(childPath(path, newName.trim())) }
                        error = r.exceptionOrNull()?.localizedMessage
                        if (r.isSuccess) {
                            newName = ""
                            refresh++
                        }
                    }
                ) { Text(stringResource(R.string.create_folder)) }
            }

            val shownError = error ?: listError
            if (shownError != null) {
                Text(text = shownError, color = MaterialTheme.colorScheme.error)
            }

            if (entries.isEmpty() && listError == null) {
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.files_empty))
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(entries) { f ->
                    val rel = f.relativeTo(fm.root).path
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (f.isDirectory) path = rel else openFile = rel
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (f.isDirectory) "${f.name}/" else f.name,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            error = runCatching { fm.delete(rel) }.exceptionOrNull()?.localizedMessage
                            refresh++
                        }) { Text(stringResource(R.string.delete)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorScreen(fm: FileManager, rel: String, onClose: () -> Unit) {
    var text by remember(rel) {
        mutableStateOf(runCatching { fm.read(rel) }.getOrDefault(""))
    }
    var message by remember { mutableStateOf<String?>(null) }
    val savedText = stringResource(R.string.saved)

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text(stringResource(R.string.back)) }
                Text(text = rel, style = MaterialTheme.typography.labelLarge)
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    val r = runCatching { fm.write(rel, text) }
                    message = if (r.isSuccess) savedText else r.exceptionOrNull()?.localizedMessage
                }) { Text(stringResource(R.string.save)) }
                Spacer(Modifier.width(12.dp))
                message?.let { Text(it) }
            }
        }
    }
}

private fun childPath(parent: String, name: String): String =
    if (parent == ".") name else "$parent/$name"
