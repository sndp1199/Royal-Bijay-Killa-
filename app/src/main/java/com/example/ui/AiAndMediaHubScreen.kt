package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PosterAspectOption
import com.example.data.PosterSizeOption
import com.example.model.ReelItem
import com.example.ui.theme.EvEmerald
import com.example.viewmodel.AiViewModel
import com.example.viewmodel.ChatBubble
import com.example.viewmodel.PosterUiState

private enum class HubSection(val label: String) {
    CHAT("AI Assistant"),
    POSTER_STUDIO("Promo Studio"),
    EV_REEL("EV Story Reel")
}

@Composable
fun AiAndMediaHubScreen(
    aiViewModel: AiViewModel,
    reels: List<ReelItem> = emptyList(),
    isManager: Boolean = false,
    builtInReelHidden: Boolean = false,
    isBusy: Boolean = false,
    onUploadPickedReel: (String, String, Uri) -> Unit = { _, _, _ -> },
    onUploadUrlReel: (String, String, String) -> Unit = { _, _, _ -> },
    onDeleteReel: (ReelItem) -> Unit = {},
    onRestoreDefaultReel: () -> Unit = {}
) {
    var activeSection by remember { mutableStateOf(HubSection.CHAT) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HubSection.entries.forEach { sec ->
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    label = { Text(sec.label) },
                    modifier = Modifier.testTag("hub_tab_${sec.name.lowercase()}")
                )
            }
        }

        when (activeSection) {
            HubSection.CHAT -> AiChatTab(aiViewModel)
            HubSection.POSTER_STUDIO -> PosterStudioTab(aiViewModel)
            HubSection.EV_REEL -> EvStoryReelTab(
                reels = reels,
                isManager = isManager,
                builtInReelHidden = builtInReelHidden,
                isBusy = isBusy,
                onUploadPickedReel = onUploadPickedReel,
                onUploadUrlReel = onUploadUrlReel,
                onDeleteReel = onDeleteReel,
                onRestoreDefaultReel = onRestoreDefaultReel
            )
        }
    }
}

@Composable
private fun AiChatTab(aiViewModel: AiViewModel) {
    val context = LocalContext.current
    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by aiViewModel.streamingReply.collectAsStateWithLifecycle()
    val isLoading by aiViewModel.isChatLoading.collectAsStateWithLifecycle()
    val chatError by aiViewModel.chatError.collectAsStateWithLifecycle()
    val useSearch by aiViewModel.useSearchGrounding.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = EvEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text("Google Search Grounding", style = MaterialTheme.typography.titleSmall)
                        Text("Live BP Highway, weather & travel info", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Switch(
                    checked = useSearch,
                    onCheckedChange = aiViewModel::toggleSearchGrounding,
                    modifier = Modifier.testTag("search_grounding_switch")
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { bubble ->
                ChatBubbleCard(bubble = bubble) { uri ->
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                }
            }
            if (isLoading) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (streamingReply.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Thinking...", style = MaterialTheme.typography.bodySmall)
                                }
                            } else {
                                Text(streamingReply!!, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            if (chatError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = chatError!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask fares, timings, BP highway...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input"),
                maxLines = 3
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val msg = input
                    input = ""
                    aiViewModel.sendMessage(msg)
                },
                enabled = !isLoading && input.isNotBlank(),
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("ai_chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = Color.White)
            }
        }
    }
}

@Composable
private fun ChatBubbleCard(
    bubble: ChatBubble,
    onOpenUrl: (String) -> Unit
) {
    val bgColor = if (bubble.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fgColor = if (bubble.isUser) Color.White else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (bubble.isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(0.90f)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!bubble.isUser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SmartToy, contentDescription = null, tint = EvEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Royal Bijay AI", style = MaterialTheme.typography.labelSmall, color = EvEmerald)
                    }
                }
                Text(bubble.text, style = MaterialTheme.typography.bodyMedium, color = fgColor)

                if (bubble.sources.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Sources:", style = MaterialTheme.typography.labelSmall, color = EvEmerald)
                        bubble.sources.take(4).forEach { src ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenUrl(src.uri) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = EvEmerald)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(src.title, style = MaterialTheme.typography.labelSmall, color = EvEmerald)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterStudioTab(aiViewModel: AiViewModel) {
    val context = LocalContext.current
    val posterState by aiViewModel.posterState.collectAsStateWithLifecycle()

    var prompt by remember {
        mutableStateOf(
            "Royal Bijay Killa Yatayat modern electric passenger van on Nepal BP Highway with Himalayan hills at golden sunrise, clean promotional poster art"
        )
    }
    var selectedAspect by remember { mutableStateOf(PosterAspectOption.RATIO_16_9) }
    var selectedSize by remember { mutableStateOf(PosterSizeOption.SIZE_1K) }
    var refBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            refBitmap = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = EvEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("EV Fleet Promo Poster Studio", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Poster Prompt") },
                        modifier = Modifier.fillMaxWidth().testTag("poster_prompt_input"),
                        minLines = 2
                    )

                    Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PosterAspectOption.entries.forEach { opt ->
                            FilterChip(
                                selected = selectedAspect == opt,
                                onClick = { selectedAspect = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }

                    Text("Output Resolution", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosterSizeOption.entries.forEach { sz ->
                            FilterChip(
                                selected = selectedSize == sz,
                                onClick = { selectedSize = sz },
                                label = { Text(sz.label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (refBitmap == null) "Reference Photo" else "Photo Ready")
                        }
                        if (refBitmap != null) {
                            OutlinedButton(onClick = { refBitmap = null }) { Text("Clear") }
                        }
                    }

                    Button(
                        onClick = { aiViewModel.generatePoster(prompt, selectedAspect, selectedSize, refBitmap) },
                        enabled = posterState !is PosterUiState.Loading && prompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_poster_button")
                    ) {
                        Text("Generate ${selectedSize.label} (${selectedAspect.label}) Poster")
                    }
                }
            }
        }

        item {
            when (val st = posterState) {
                is PosterUiState.Idle -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Generate custom festival banners, WhatsApp flyers, or EV van posters with Nano Banana.",
                            modifier = Modifier.padding(18.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is PosterUiState.Loading -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Generating high-resolution poster (30-60s)...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is PosterUiState.Success -> {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Image(
                            bitmap = st.bitmap.asImageBitmap(),
                            contentDescription = "Generated Promo Poster",
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.FillWidth
                        )
                    }
                }
                is PosterUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Poster generation error: ${st.message}",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EvStoryReelTab(
    reels: List<ReelItem>,
    isManager: Boolean,
    builtInReelHidden: Boolean,
    isBusy: Boolean,
    onUploadPickedReel: (String, String, Uri) -> Unit,
    onUploadUrlReel: (String, String, String) -> Unit,
    onDeleteReel: (ReelItem) -> Unit,
    onRestoreDefaultReel: () -> Unit
) {
    var reelTitle by remember { mutableStateOf("") }
    var reelCaption by remember { mutableStateOf("") }
    var reelUrl by remember { mutableStateOf("") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadPickedReel(
                reelTitle.trim().ifBlank { "Royal Bijay EV Story Reel" },
                reelCaption.trim(),
                uri
            )
            reelTitle = ""
            reelCaption = ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isManager) {
            item {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Manager Reel Upload & Manage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = reelTitle,
                            onValueChange = { reelTitle = it },
                            label = { Text("Reel Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = reelCaption,
                            onValueChange = { reelCaption = it },
                            label = { Text("Caption (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload Reel from Phone")
                        }
                        OutlinedTextField(
                            value = reelUrl,
                            onValueChange = { reelUrl = it },
                            label = { Text("Or Video URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onUploadUrlReel(reelTitle, reelCaption, reelUrl)
                                    reelTitle = ""
                                    reelCaption = ""
                                    reelUrl = ""
                                },
                                enabled = !isBusy && reelTitle.trim().length >= 2 && reelUrl.trim().length >= 5,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Publish Link")
                            }
                            if (builtInReelHidden) {
                                OutlinedButton(onClick = onRestoreDefaultReel) {
                                    Icon(Icons.Default.Restore, contentDescription = "Restore default reel", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Restore Default")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (reels.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No EV reels published yet.",
                        modifier = Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(reels, key = { it.id }) { reel ->
                Card(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.PlayCircle, contentDescription = null, tint = EvEmerald)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(reel.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (reel.caption.isNotBlank()) {
                                        Text(reel.caption, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            if (isManager) {
                                IconButton(onClick = { onDeleteReel(reel) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete reel",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(380.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(Uri.parse(reel.videoUrl))
                                        val controller = MediaController(ctx)
                                        controller.setAnchorView(this)
                                        setMediaController(controller)
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            start()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
