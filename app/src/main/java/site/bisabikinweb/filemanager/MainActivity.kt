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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    private var treeUri by mutableStateOf<Uri?>(null)
    private val openTree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            treeUri = uri
            getSharedPreferences("bisa_file", MODE_PRIVATE).edit().putString("tree", uri.toString()).apply()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        treeUri = getSharedPreferences("bisa_file", MODE_PRIVATE).getString("tree", null)?.let(Uri::parse)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFB6FF00), background = androidx.compose.ui.graphics.Color(0xFF101510), surface = androidx.compose.ui.graphics.Color(0xFF1B241C))) {
                BisaFileApp(treeUri, { openTree.launch(null) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BisaFileApp(rootUri: Uri?, onChooseRoot: () -> Unit) {
    val context = LocalContext.current
    val root = remember(rootUri) { rootUri?.let { DocumentFile.fromTreeUri(context, it) } }
    var navigation by remember(rootUri) { mutableStateOf(listOfNotNull(root)) }
    val current = navigation.lastOrNull()
    var refresh by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<DocumentFile?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    Scaffold(topBar = {
        TopAppBar(title = { Column { Text("BisaFile Manager"); Text(current?.name ?: "Pilih penyimpanan", style = MaterialTheme.typography.labelSmall) } },
            actions = { IconButton(onClick = onChooseRoot) { Icon(Icons.Default.FolderOpen, "Pilih folder") }; IconButton(onClick = { newFolder = true }, enabled = current != null) { Icon(Icons.Default.CreateNewFolder, "Folder baru") } })
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (current == null) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.FolderOpen, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp)); Text("Akses penyimpanan dengan aman")
                        Text("Pilih folder yang ingin kamu kelola.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(16.dp)); Button(onClick = onChooseRoot) { Text("Pilih penyimpanan") }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { if (navigation.size > 1) { navigation = navigation.dropLast(1); refresh++ } }, enabled = navigation.size > 1) { Text("Kembali") }
                    Text(current?.name ?: "Folder", Modifier.align(Alignment.CenterVertically), maxLines = 1)
                }
                val entries = remember(current, refresh) { current?.listFiles()?.sortedWith(compareBy<DocumentFile> { !it.isDirectory }.thenBy { it.name?.lowercase() }) ?: emptyList() }
                if (entries.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Folder ini kosong") }
                else LazyColumn {
                    items(entries, key = { it.uri.toString() }) { file ->
                        ListItem(
                            headlineContent = { Text(file.name ?: "Tanpa nama", maxLines = 1) },
                            supportingContent = { Text(if (file.isDirectory) "Folder" else "${formatSize(file.length())} • ${file.type ?: "File"}") },
                            leadingContent = { Icon(if (file.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, null, tint = MaterialTheme.colorScheme.primary) },
                            trailingContent = { IconButton(onClick = { selected = file }) { Icon(Icons.Default.MoreVert, "Aksi") } },
                            modifier = Modifier.clickable { if (file.isDirectory) { navigation = navigation + file; refresh++ } else selected = file }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
    if (newFolder) AlertDialog(onDismissRequest = { newFolder = false }, title = { Text("Buat folder") },
        text = { OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Nama folder") }) },
        confirmButton = { TextButton(onClick = { val name = folderName.trim(); if (name.isNotEmpty() && current?.findFile(name) == null) current?.createDirectory(name); folderName = ""; newFolder = false; refresh++ }) { Text("Buat") } },
        dismissButton = { TextButton(onClick = { newFolder = false }) { Text("Batal") } })
    selected?.let { file ->
        var rename by remember(file) { mutableStateOf(false) }
        var newName by remember(file) { mutableStateOf(file.name ?: "") }
        AlertDialog(onDismissRequest = { selected = null }, title = { Text(file.name ?: "Item") },
            text = { Column {
                Text(if (file.isDirectory) "Folder" else "Ukuran: ${formatSize(file.length())}")
                Text("Diubah: ${DateFormat.getDateTimeInstance().format(Date(file.lastModified()))}", style = MaterialTheme.typography.bodySmall)
                if (rename) OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Nama baru") })
            } },
            confirmButton = { Column(horizontalAlignment = Alignment.End) {
                if (!file.isDirectory && file.name?.endsWith(".zip", ignoreCase = true) == true) {
                    TextButton(onClick = {
                        try {
                            val count = FileOperations.extractZip(context.contentResolver, file, current!!)
                            notice = "Ekstraksi selesai. File diproses: $count"
                        } catch (e: Exception) { notice = "Ekstraksi gagal: ${e.message ?: "Kesalahan tidak diketahui"}" }
                        selected = null; refresh++
                    }) { Text("Ekstrak di sini") }
                }
                if (!file.isDirectory && current != null) {
                    TextButton(onClick = {
                        try {
                            val base = (file.name ?: "arsip").substringBeforeLast(".", file.name ?: "arsip")
                            val zipped = FileOperations.createZip(context.contentResolver, listOf(file), current!!, "$base.zip")
                            notice = "ZIP dibuat: ${zipped.name}"
                        } catch (e: Exception) { notice = "Gagal membuat ZIP: ${e.message ?: "Kesalahan tidak diketahui"}" }
                        selected = null; refresh++
                    }) { Text("Buat ZIP") }
                }
                if (!file.isDirectory) {
                    Row {
                        TextButton(onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW).setDataAndType(file.uri, file.type ?: "*/*")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(Intent.createChooser(intent, "Buka dengan"))
                            } catch (e: Exception) {
                                notice = "Tidak ada aplikasi yang dapat membuka file ini."
                            }
                            selected = null
                        }) { Text("Buka") }
                        TextButton(onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_SEND).setType(file.type ?: "*/*")
                                    .putExtra(Intent.EXTRA_STREAM, file.uri)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(Intent.createChooser(intent, "Bagikan file"))
                            } catch (e: Exception) {
                                notice = "File tidak dapat dibagikan: ${e.message ?: "kesalahan"}"
                            }
                            selected = null
                        }) { Text("Bagikan") }
                    }
                }
                Row {
                    TextButton(onClick = { rename = true }) { Text("Ganti nama") }
                    TextButton(onClick = { file.delete(); selected = null; refresh++ }) { Text("Hapus") }
                    TextButton(onClick = { selected = null }) { Text("Tutup") }
                }
            } },
            dismissButton = { if (rename) TextButton(onClick = { if (newName.isNotBlank()) file.renameTo(newName.trim()); rename = false; selected = null; refresh++ }) { Text("Simpan") } })
    }
    notice?.let { result ->
        AlertDialog(onDismissRequest = { notice = null }, title = { Text("BisaFile Manager") }, text = { Text(result) },
            confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } })
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
}
