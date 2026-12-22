package com.sovia.music.ui.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sovia.music.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomThumbnailMenu(onEdit:()->Unit,onRemove:()->Unit,onDismiss:()->Unit) {
    var consumed by remember{mutableStateOf(false)}
    val edit by rememberUpdatedState(onEdit)
    val remove by rememberUpdatedState(onRemove)
    val dismiss by rememberUpdatedState(onDismiss)
    val choices=listOf(R.string.choose_from_library to R.drawable.insert_photo,R.string.remove_custom_image to R.drawable.delete)
    LazyColumn(contentPadding=PaddingValues(start=8.dp,top=8.dp,end=8.dp,
        bottom=8.dp+WindowInsets.systemBars.asPaddingValues().calculateBottomPadding())) {
        items(choices,key={it.first}){choice->
            ListItem(headlineContent={Text(stringResource(choice.first))},
                leadingContent={Icon(painterResource(choice.second),contentDescription=null)},
                modifier=Modifier.clickable(enabled=!consumed) {
                    if(!consumed){
                        consumed=true
                        if(choice.first==R.string.choose_from_library) edit() else remove()
                        dismiss()
                    }
                })
        }
    }
}
