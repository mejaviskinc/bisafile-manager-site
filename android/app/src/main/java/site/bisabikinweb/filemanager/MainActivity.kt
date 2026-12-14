package site.bisabikinweb.filemanager

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    private var onFolderPicked: ((Uri?) -> Unit)? = null
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        onFolderPicked?.invoke(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = androidx.compose.ui.graphics.Color(0xFFB6FF00),
                background = androidx.compose.ui.graphics.Color(0xFF101410),
                surface = androidx.compose.ui.graphics.Color(0xFF1B241B)
            )) {
                BisaFileApp(
                    onChooseFolder = { callback -> onFolderPicked = callback; folderPicker.launch(null) },
                    documentFile = { uri -> DocumentFile.fromTreeUri(this, uri) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BisaFileApp(
    onChooseFolder: ((Uri?) -> Unit) -> Unit,
    documentFile: (Uri) -> DocumentFile?
) {
    var rootUri by remember { mutableStateOf<Uri?>(null) }
    var current by remember { mutableStateOf<DocumentFile?>(null) }
    var entries by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    var createDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DocumentFile?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun reload(folder: DocumentFile? = current) {
        current = folder
        entries = folder?.listFiles()?.sortedWith(compareBy<DocumentFile> { !it.isDirectory }.thenBy { it.name?.lowercase().orEmpty() }) ?: emptyList()
        refresh++
    }

    LaunchedEffect(rootUri) {
        rootUri?.let { uri -> documentFile(uri)?.let { reload(it) } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text("BisaFile Manager"); Text(current?.name ?: "Pilih penyimpanan", style = MaterialTheme.typography.labelSmall) } },
                actions = {
                    IconButton(onClick = { current?.let { reload(it) } }) { Icon(Icons.Default.Refresh, "Refresh") }
                    IconButton(onClick = { createDialog = true }, enabled = current != null) { Icon(Icons.Default.CreateNewFolder, "Buat folder") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = {
                onChooseFolder { uri ->
                    if (uri != null) { rootUri = uri; message = "Folder berhasil dibuka" }
                }
            }, icon = { Icon(Icons.Default.FolderOpen, null) }, text = { Text("Pilih folder") })
        },
        snackbarHost = { SnackbarHost(remember { SnackbarHostState() }) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssistChip(onClick = { current?.let { folder ->
                    val parent = folder.parentFile
                    if (parent != null) reload(parent) else rootUri?.let { documentFile(it)?.let(::reload) }
                } }, label = { Text("Naik satu folder") }, leadingIcon = { Icon(Icons.Default.ArrowUpward, null) })
                Spacer(Modifier.width(8.dp))
                Text("${entries.size} item", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(8.dp))
            if (current == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Folder, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        Text("Belum ada folder yang dibuka")
                        Text("Pilih penyimpanan untuk mulai mengelola file.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Folder ini masih kosong") }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(entries, key = { it.uri.toString() }) { item ->
                        ListItem(
                            headlineContent = { Text(item.name ?: "Tanpa nama", maxLines = 1) },
                            supportingContent = { Text(if (item.isDirectory) "Folder" else "${formatSize(item.length())} • ${DateFormat.getDateInstance().format(Date(item.lastModified()))}") },
                            leadingContent = { Icon(if (item.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, null, tint = if (item.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) },
                            trailingContent = { IconButton(onClick = { selected = item }) { Icon(Icons.Default.MoreVert, "Aksi") } },
                            modifier = Modifier.clickable { if (item.isDirectory) reload(item) else selected = item },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
                        )
                    }
                }
            }
        }
    }

    if (createDialog) {
        AlertDialog(
            onDismissRequest = { createDialog = false },
            title = { Text("Folder baru") },
            text = { OutlinedTextField(value = newFolderName, onValueChange = { newFolderName = it }, label = { Text("Nama folder") }, singleLine = true) },
            confirmButton = { TextButton(onClick = {
                val name = newFolderName.trim()
                if (name.isNotEmpty() && current?.findFile(name) == null) {
                    if (current?.createDirectory(name) != null) message = "Folder dibuat" else message = "Gagal membuat folder"
                    reload()
                } else message = "Nama kosong atau sudah digunakan"
                newFolderName = ""; createDialog = false
            }) { Text("Buat") } },
            dismissButton = { TextButton(onClick = { createDialog = false }) { Text("Batal") } }
        )
    }

    selected?.let { item ->
        var renameMode by remember(item.uri) { mutableStateOf(false) }
        var renameValue by remember(item.uri) { mutableStateOf(item.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(item.name ?: "File") },
            text = {
                if (renameMode) OutlinedTextField(value = renameValue, onValueChange = { renameValue = it }, label = { Text("Nama baru") })
                else Text(if (item.isDirectory) "Folder" else "Ukuran: ${formatSize(item.length())}\nLokasi: ${item.uri}")
            },
            confirmButton = {
                if (renameMode) TextButton(onClick = {
                    val ok = renameValue.isNotBlank() && item.renameTo(renameValue.trim())
                    message = if (ok) "Nama berhasil diubah" else "Gagal mengubah nama"
                    selected = null; reload()
                }) { Text("Simpan") }
                else TextButton(onClick = { renameMode = true }) { Text("Ubah nama") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val ok = item.delete()
                        message = if (ok) "Item dihapus" else "Gagal menghapus item"
                        selected = null; reload()
                    }) { Text("Hapus") }
                    TextButton(onClick = { selected = null }) { Text("Tutup") }
                }
            }
        )
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    else -> "${bytes / (1024L * 1024 * 1024)} GB"
}
