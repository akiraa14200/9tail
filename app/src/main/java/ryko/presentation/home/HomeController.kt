package ryko.presentation.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.track.anilist.AnilistCatalogueApi
import eu.kanade.tachiyomi.data.track.anilist.CatalogueManga
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.base.controller.BaseComposeController
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import ryko.presentation.manga.components.MangaCover

class HomeController : BaseComposeController() {

    private val catalogueApi by lazy {
        AnilistCatalogueApi(
            Injekt.get<NetworkHelper>().client,
            Injekt.get<Json>(),
        )
    }

    @Composable
    override fun ScreenContent() {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val manga = remember { mutableStateListOf<CatalogueManga>() }
        var searchText by remember { mutableStateOf("") }
        var activeSearch by remember { mutableStateOf<String?>(null) }
        var page by remember { mutableStateOf(1) }
        var hasNextPage by remember { mutableStateOf(true) }
        var isLoading by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }

        suspend fun loadPage(reset: Boolean) {
            if (isLoading) return
            isLoading = true
            error = null
            if (reset) {
                page = 1
                hasNextPage = true
            }
            try {
                val result = catalogueApi.getMangaPage(page, activeSearch)
                if (reset) manga.clear()
                manga.addAll(result.media.filterNot { item -> manga.any { it.id == item.id } })
                hasNextPage = result.hasNextPage
                page += 1
            } catch (e: Exception) {
                error = e.message ?: "Could not load AniList catalogue."
            } finally {
                isLoading = false
            }
        }

        LaunchedEffect(Unit) {
            loadPage(reset = true)
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Discover manga",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
            )
            Text(
                text = "Explore the AniList manga catalogue",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Search manga") },
                )
                Button(
                    onClick = {
                        activeSearch = searchText.trim().ifBlank { null }
                        scope.launch { loadPage(reset = true) }
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text("Search")
                }
            }

            when {
                error != null && manga.isEmpty() -> {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                    Button(onClick = { scope.launch { loadPage(reset = true) } }) { Text("Retry") }
                }
                manga.isEmpty() && isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(manga, key = { it.id }) { item ->
                            Card(
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://anilist.co/manga/${item.id}")),
                                    )
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    MangaCover(
                                        data = item.coverImage.large,
                                        modifier = Modifier.fillMaxWidth(),
                                        ratio = 2f / 3f,
                                        contentDescription = item.title.userPreferred,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = item.title.userPreferred,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        minLines = 2,
                                    )
                                    Text(
                                        text = listOfNotNull(item.format?.replace('_', ' '), item.averageScore?.let { "${it}%" }).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (hasNextPage) {
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                                Button(
                                    onClick = { scope.launch { loadPage(reset = false) } },
                                    enabled = !isLoading,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                ) {
                                    if (isLoading) CircularProgressIndicator()
                                    else Text("Load more")
                                }
                            }
                        }
                    }
                    if (error != null) {
                        Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
                    }
                }
            }
        }
    }
}
