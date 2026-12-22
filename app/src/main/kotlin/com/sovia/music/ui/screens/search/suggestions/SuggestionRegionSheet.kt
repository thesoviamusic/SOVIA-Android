package com.sovia.music.ui.screens.search.suggestions

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sovia.music.R
import com.sovia.music.constants.SuggestionRegionSlugToName
import com.sovia.music.ui.component.RemoteFocus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestionRegionSheet(
    currentRegionSlug: String,
    onRegionSelected: (String)->Unit,
    onDismiss: ()->Unit,
) {
    var query by remember { mutableStateOf("") }
    val regions=remember(query) {
        SuggestionRegionSlugToName.entries.filter {
            it.key!="system" && it.value.contains(query,ignoreCase=true)
        }.map { it.key to it.value }
    }
    val list=rememberLazyListState()
    val sheet=rememberModalBottomSheetState()
    val scope=rememberCoroutineScope()
    val selectedCallback by rememberUpdatedState(onRegionSelected)
    val dismissCallback by rememberUpdatedState(onDismiss)
    var closing by remember { mutableStateOf(false) }
    val choose: (String)->Unit = { slug ->
        if(!closing) {
            closing=true
            selectedCallback(slug)
            scope.launch {
                try {
                    sheet.hide()
                    if(!sheet.isVisible) dismissCallback()
                } finally {
                    closing=false
                }
            }
        }
    }
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=sheet) {
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Text(stringResource(R.string.suggestion_choose_region),style=MaterialTheme.typography.labelLarge)
            DockedSearchBar(
                inputField={
                    SearchBarDefaults.InputField(
                        query=query,onQueryChange={query=it},onSearch={},expanded=false,onExpandedChange={},
                        placeholder={Text(stringResource(R.string.suggestion_search_regions))},
                        leadingIcon={Icon(Icons.Default.Search,stringResource(R.string.suggestion_search_desc))},
                    )
                },
                expanded=false,onExpandedChange={},
                modifier=Modifier.fillMaxWidth().padding(16.dp),
            ) {}
            LazyColumn(state=list,modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp)
                .clip(RoundedCornerShape(24.dp))) {
                item(key="system-title") {
                    Text(stringResource(R.string.suggestion_system),style=MaterialTheme.typography.titleSmall,
                        modifier=Modifier.padding(start=16.dp,end=16.dp,bottom=16.dp))
                }
                item(key="system-option") {
                    RegionListItem(
                        headlineContent={Text(stringResource(R.string.suggestion_system_default))},
                        selected=currentRegionSlug=="system",items=1,index=0,onClick={choose("system")},
                    )
                }
                item(key="region-title") {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.suggestion_countries_regions),style=MaterialTheme.typography.titleSmall,
                        modifier=Modifier.padding(top=14.dp,bottom=16.dp,start=16.dp,end=16.dp))
                }
                itemsIndexed(regions,key={_,it->it.first}) { index,(slug,name) ->
                    RegionListItem(headlineContent={Text(name)},selected=slug==currentRegionSlug,
                        items=regions.size,index=index,onClick={choose(slug)})
                    Spacer(Modifier.height(2.dp))
                }
                item(key="region-bottom") { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
    LaunchedEffect(query) {
        if(regions.isNotEmpty()) list.scrollToItem(0)
    }
}

@Composable
fun RegionListItem(
    headlineContent: @Composable (()->Unit),
    selected: Boolean,
    items: Int,
    index: Int,
    supportingContent: @Composable (()->Unit)? = null,
    onClick: ()->Unit,
) {
    val interactions=remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    fun radius(edge: Boolean)=when {
        pressed->36.dp
        edge->20.dp
        else->4.dp
    }
    val top by animateDpAsState(radius(items==1||index==0),label="top")
    val bottom by animateDpAsState(radius(items==1||index==items-1),label="bottom")
    val shape=if(selected) CircleShape else RoundedCornerShape(
        topStart=top,topEnd=top,bottomStart=bottom,bottomEnd=bottom)
    val palette=MaterialTheme.colorScheme
    ListItem(
        headlineContent=headlineContent,supportingContent=supportingContent,
        leadingContent=if(selected) ({Icon(Icons.Default.Check,stringResource(R.string.suggestion_selected_desc))}) else null,
        colors=if(selected) ListItemDefaults.colors(containerColor=palette.primaryContainer.copy(alpha=0.3f),
            leadingIconColor=palette.primary)
        else ListItemDefaults.colors(containerColor=palette.surfaceVariant.copy(alpha=0.5f)),
        modifier=Modifier.clip(shape).clickable(onClick=onClick,interactionSource=interactions,indication=RemoteFocus),
    )
}
