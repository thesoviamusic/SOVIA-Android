package com.sovia.music.ui.component

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun <T> EnumDialog(
    onDismiss:()->Unit,onSelect:(T)->Unit,title:String,current:T,values:List<T>,
    valueText:@Composable (T)->String,valueDescription:(@Composable (T)->String)?=null,
) {
    ListDialog(onDismiss=onDismiss) {
        items(values) { value->
            val selected=value==current
            Row(Modifier.fillMaxWidth().selectable(selected=selected,role=Role.RadioButton,
                onClick={onSelect(value)}).padding(horizontal=16.dp,vertical=12.dp),
                verticalAlignment=Alignment.CenterVertically) {
                RadioButton(selected=selected,onClick=null)
                Column(Modifier.padding(start=16.dp)) {
                    Text(valueText(value))
                    valueDescription?.let { description->
                        Text(description(value),style=MaterialTheme.typography.bodySmall,
                            color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
