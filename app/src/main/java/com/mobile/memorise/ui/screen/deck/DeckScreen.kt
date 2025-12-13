package com.mobile.memorise.ui.screen.deck

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add // Tambah import ini
//import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.mobile.memorise.ui.component.DeleteConfirmDialog
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobile.memorise.R
import com.mobile.memorise.navigation.MainRoute
import com.mobile.memorise.ui.screen.main.CreateOptionItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import com.mobile.memorise.ui.theme.*
import android.net.Uri

// Model Data Deck (Sesuai JSON)
@Serializable
data class DeckItemData(
    @SerialName("id") val id: String,
    @SerialName("deck_name") val deckName: String,
    @SerialName("card_count") val cardCount: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckScreen(
    folderId: String,
    folderName: String,
    onBackClick: () -> Unit,
    onDeckClick: (String, String) -> Unit = { _, _ -> },
    onNavigate: (String) -> Unit = {},
    deckRemoteViewModel: com.mobile.memorise.ui.viewmodel.DeckRemoteViewModel = androidx.hilt.navigation.compose.hiltViewModel()
) {
    val context = LocalContext.current
    val deckState by deckRemoteViewModel.deckListState.collectAsState()
    var deckList by remember { mutableStateOf(listOf<DeckItemData>()) }

    // --- TAMBAHAN 1: State untuk Bottom Sheet ---
    val sheetState = rememberModalBottomSheetState()
    var showBottomSheet by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var selectedMoveDeck by remember { mutableStateOf<DeckItemData?>(null) }
    var selectedTargetFolderId by remember { mutableStateOf<String?>(null) }
    val foldersState by deckRemoteViewModel.foldersState.collectAsState()
    val deckMutationState by deckRemoteViewModel.deckMutationState.collectAsState()

    val isUnassignedFolder = remember(folderId) {
        folderId.isBlank() || folderId.equals("unassigned", ignoreCase = true)
    }

    LaunchedEffect(folderId) {
        deckRemoteViewModel.loadDecks(
            folderId = if (isUnassignedFolder) null else folderId,
            unassigned = if (isUnassignedFolder) true else null
        )
        deckRemoteViewModel.loadFolders()
    }

    LaunchedEffect(deckState) {
        if (deckState is com.mobile.memorise.util.Resource.Success) {
            deckList = deckState.data?.map {
                DeckItemData(
                    id = it.id,
                    deckName = it.name,
                    cardCount = it.cardsCount ?: 0
                )
            } ?: emptyList()
        }
    }

    // Auto refresh setelah CRUD deck
    LaunchedEffect(deckMutationState) {
        when (deckMutationState) {
            is com.mobile.memorise.util.Resource.Success -> {
                // Refresh deck list setelah create/update/delete/move deck
                deckRemoteViewModel.loadDecks(
                    folderId = if (isUnassignedFolder) null else folderId,
                    unassigned = if (isUnassignedFolder) true else null
                )
                deckRemoteViewModel.resetMutationState()
                if (showMoveDialog) {
                    showMoveDialog = false
                    selectedMoveDeck = null
                    selectedTargetFolderId = null
                }
            }
            is com.mobile.memorise.util.Resource.Error -> {
                // Error sudah dihandle di ViewModel
            }
            else -> {}
        }
    }

// --- TAMBAHAN DELETE DIALOG STATE ---
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deckToDelete by remember { mutableStateOf<DeckItemData?>(null) }


    Scaffold(
        containerColor = Color(0xFFF8F9FB),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = folderName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color(0xFF1A1C24)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF1A1C24)
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color(0xFFF8F9FB)
                )
            )
        },
        // --- TAMBAHAN 1: FLOATING ACTION BUTTON ---
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showBottomSheet = true }, // UBAH: Set showBottomSheet jadi true,
                containerColor = WhitePurple, // Pastikan warna ini ada di Theme.kt
                contentColor = BrightBlue,  // Icon warna putih
                shape = CircleShape,         // Bentuk bulat penuh
                modifier = Modifier.padding(bottom = 16.dp) // Jarak sedikit dari bawah agar tidak nempel tepi
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Deck",
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize()
            // Note: Modifier padding(innerPadding) SUDAH DIHAPUS disini (sudah benar)
        ) {
            if (deckList.isEmpty()) {
                // Empty State
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.empty),
                            contentDescription = "No Decks",
                            modifier = Modifier.size(200.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = "No Decks yet!",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A1C24)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Let’s create a deck for you to learn!",
                            fontSize = 14.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // --- LIST DECK ---
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + 24.dp,

                        // --- TAMBAHAN 2: PADDING BAWAH EKSTRA BESAR ---
                        // Ditambah 100.dp (bukan 24.dp) agar scroll bisa naik tinggi
                        // Melewati FAB sehingga titik tiga item terakhir aman.
                        bottom = innerPadding.calculateBottomPadding() + 100.dp,

                        start = 24.dp,
                        end = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(deckList) { deck ->
                        DeckItemView(
                            data = deck,
                            onClick = { onDeckClick(deck.id, deck.deckName) },
                            onEditClicked = {
                                onNavigate(MainRoute.EditDeck.createRoute(deck.id, deck.deckName))
                            },
                            onMoveClicked = {
                                selectedMoveDeck = deck
                                val folderOptions = (foldersState as? com.mobile.memorise.util.Resource.Success)?.data.orEmpty()
                                    .filter { it.id != folderId }
                                selectedTargetFolderId = folderOptions.firstOrNull()?.id
                                showMoveDialog = true
                            },
                            // --- TAMBAHAN: handler untuk delete ---
                            onDeleteClicked = {
                                deckToDelete = deck   // simpan deck yang mau dihapus
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            }
        }
        // --- TAMBAHAN 3: KODE MODAL BOTTOM SHEET ---
        if (showBottomSheet) {
            ModalBottomSheet(
                onDismissRequest = {
                    showBottomSheet = false
                },
                sheetState = sheetState,
                containerColor = Color.White // Sesuaikan warna background sheet
            ) {
                // Panggil konten Bottom Sheet yang sudah kamu buat
                CreateBottomSheetContent(
                    onNavigate = { route ->
                        // Tutup sheet dulu
                        showBottomSheet = false
                        // Lalu navigasi
                        val isCreateDeckRoute = route.startsWith(MainRoute.CreateDeck.route.substringBefore("?"))
                        val finalRoute = if (isCreateDeckRoute) {
                            if (isUnassignedFolder) {
                                "create_deck"
                            } else {
                                "create_deck?folderId=${Uri.encode(folderId)}&folderName=${Uri.encode(folderName)}"
                            }
                        } else route
                        onNavigate(finalRoute)
                    }
                )
            }
        }

        if (showDeleteDialog && deckToDelete != null) {
            DeleteConfirmDialog(
                onCancel = {
                    showDeleteDialog = false
                    deckToDelete = null
                },
                onDelete = {
                    deckRemoteViewModel.deleteDeck(deckToDelete!!.id, folderId)
                    deckList = deckList.filter { it.deckName != deckToDelete!!.deckName }
                    showDeleteDialog = false
                    deckToDelete = null
                }
            )
        }

        if (showMoveDialog) {
            val folders = (foldersState as? com.mobile.memorise.util.Resource.Success)?.data.orEmpty()
                .filter { it.id != folderId }
            AlertDialog(
                onDismissRequest = { showMoveDialog = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deckRemoteViewModel.moveDeck(
                                id = selectedMoveDeck?.id ?: return@TextButton,
                                folderId = selectedTargetFolderId
                            )
                        },
                        enabled = deckMutationState !is com.mobile.memorise.util.Resource.Loading
                    ) { Text("Move") }
                },
                dismissButton = { TextButton(onClick = { showMoveDialog = false }) { Text("Cancel") } },
                title = { Text("Move deck") },
                text = {
                    Column {
//                        Row(
//                            verticalAlignment = Alignment.CenterVertically,
//                            modifier = Modifier
//                                .fillMaxWidth()
//                                .clickable {
//                                    selectedTargetFolderId = null
//                                }
//                                .padding(vertical = 6.dp)
//                        ) {
//                            RadioButton(
//                                selected = selectedTargetFolderId == null,
//                                onClick = { selectedTargetFolderId = null }
//                            )
//                            Spacer(Modifier.width(8.dp))
//                            Text("Unassigned")
//                        }
                        if (folders.isEmpty()) {
                            Text("No other folders available.")
                        } else {
                            folders.forEach { folder ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedTargetFolderId = folder.id }
                                        .padding(vertical = 6.dp)
                                ) {
                                    RadioButton(
                                        selected = selectedTargetFolderId == folder.id,
                                        onClick = { selectedTargetFolderId = folder.id }
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(folder.name)
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun DeckItemView(
    data: DeckItemData,
    onClick: () -> Unit,
    onMoveClicked: () -> Unit = {},
    onEditClicked: () -> Unit = {},
    onDeleteClicked: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 2. Icon Deck (Drawable: deck.xml)
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFEDE7F6)), // Background ungu muda (sesuai gambar referensi)
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.deck), // Icon Deck kamu
                    contentDescription = null,
                    tint = Color(0xFF5E35B1), // Warna tint ungu tua (opsional, sesuaikan icon asli)
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Info Deck
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = data.deckName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF1A1C24)
                )
                Spacer(modifier = Modifier.height(4.dp))
                // Menampilkan jumlah kartu
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.deck), // Icon kecil (opsional)
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Color.Gray
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${data.cardCount} Cards",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }

            // 5. Menu Titik Tiga (Edit & Delete)
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = Color.Gray
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.background(Color.White)
                ) {
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painterResource(R.drawable.move),
                                    contentDescription = "Move",
                                    tint = Color(0xFF0961F5)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Move", fontSize = 14.sp, color = TextBlack)
                            }
                        },
                        onClick = { expanded = false
                            onMoveClicked()
                        }

                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = DividerDefaults.Thickness,
                        color = Color.Gray.copy(alpha = 0.3f)
                    )
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFFFF9800))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Edit", fontSize = 14.sp, color = TextBlack)
                            }
                        },
                        onClick = { expanded = false
                            onEditClicked()
                        }

                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = DividerDefaults.Thickness,
                        color = Color.Gray.copy(alpha = 0.3f)
                    )
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Delete", fontSize = 14.sp, color = TextBlack)
                            }
                        },
                        onClick = { expanded = false
                            onDeleteClicked()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun CreateBottomSheetContent(
    onNavigate: (String) -> Unit // Ganti parameter navController dengan callback string
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 48.dp)
            .navigationBarsPadding()
    ) {
        Text(
            text = "Create New",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextGray,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        CreateOptionItem(
            painter = painterResource(id = R.drawable.cdeck),
            title = "Create Deck",
            subtitle = "Organize flashcard into decks",
            onClick = { onNavigate(MainRoute.CreateDeck.route) }
        )

//        Spacer(modifier = Modifier.height(16.dp))

//        // UPDATE BAGIAN INI
//        CreateOptionItem(
//            painter = painterResource(id = R.drawable.cai),
//            title = "Generate With AI",
//            subtitle = "Create cards with AI",
//            onClick = {
//                // Panggil fungsi onNavigate agar sheet tertutup dulu baru pindah
//                onNavigate(MainRoute.AiGeneration.route)
//            }
//        )
    }
}