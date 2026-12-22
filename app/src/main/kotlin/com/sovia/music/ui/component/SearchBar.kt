package com.sovia.music.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sovia.music.R
import com.sovia.music.constants.AppBarHeight

val InputFieldHeight = 48.dp
internal val TopAppBarVerticalPadding: Dp = 8.dp
internal val TopAppBarHorizontalPadding: Dp = 12.dp
val SearchBarIconOffsetX: Dp = 4.dp

@ExperimentalMaterial3Api
@Composable
fun TopSearch(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: (String) -> Unit,
    active: Boolean,
    onActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    shape: Shape? = null,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ),
    scrollBehavior: TopAppBarScrollBehavior? = null,
    windowInsets: WindowInsets = WindowInsets.systemBars,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    focusRequester: FocusRequester = remember { FocusRequester() },
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val palette = MaterialTheme.colorScheme
    val fieldColors = TextFieldDefaults.colors(
        focusedTextColor=palette.onSurface,unfocusedTextColor=palette.onSurfaceVariant,
        focusedContainerColor=Color.Transparent,unfocusedContainerColor=Color.Transparent,
        disabledContainerColor=Color.Transparent,cursorColor=palette.primary,
        focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent,
    )
    Box(modifier) {
        TopAppBar(
            title = {
                SearchEditor(query,onQueryChange,onSearch,active,onActiveChange,enabled,
                    placeholder,fieldColors,interactionSource,focusRequester)
            },
            navigationIcon={ leadingIcon?.invoke() },
            actions={ trailingIcon?.invoke() },
            colors=colors,scrollBehavior=scrollBehavior,windowInsets=windowInsets,
        )
        if (active) {
            val inset = windowInsets.asPaddingValues().calculateTopPadding()
            Column(Modifier.fillMaxWidth().padding(top=AppBarHeight+inset).background(palette.surface),
                content=content)
        }
    }
    BackHandler(enabled=active) { onActiveChange(false) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchEditor(
    value: TextFieldValue,
    change: (TextFieldValue)->Unit,
    submit: (String)->Unit,
    active: Boolean,
    activate: (Boolean)->Unit,
    enabled: Boolean,
    placeholder: (@Composable ()->Unit)?,
    colors: TextFieldColors,
    interaction: MutableInteractionSource,
    focus: FocusRequester,
) {
    val onActivate by rememberUpdatedState(activate)
    val isFocused by interaction.collectIsFocusedAsState()
    val style = LocalTextStyle.current
    val color = style.color.takeOrElse { if(isFocused) colors.focusedTextColor else colors.unfocusedTextColor }
    val fieldLabel = stringResource(R.string.search)
    val suggestionsLabel = stringResource(R.string.pc_search_suggestions)
    val input = Modifier.fillMaxWidth().height(InputFieldHeight).focusRequester(focus)
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(pass=PointerEventPass.Initial)
                if (waitForUpOrCancellation(pass=PointerEventPass.Initial)!=null) onActivate(true)
            }
        }
        .semantics {
            contentDescription=fieldLabel
            if(active) stateDescription=suggestionsLabel
        }
        .onKeyEvent { event ->
            if(enabled && event.key==Key.Enter) {
                if(event.type==KeyEventType.KeyUp) submit(value.text)
                true
            } else false
        }
    BasicTextField(
        value=value,onValueChange=change,modifier=input,enabled=enabled,singleLine=true,
        textStyle=style.merge(TextStyle(color=color)),cursorBrush=SolidColor(colors.cursorColor),
        keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
        keyboardActions=KeyboardActions(onSearch={submit(value.text)}),
        interactionSource=interaction,
        decorationBox={ inner ->
            TextFieldDefaults.DecorationBox(
                value=value.text,innerTextField=inner,enabled=enabled,singleLine=true,
                visualTransformation=VisualTransformation.None,interactionSource=interaction,
                placeholder=placeholder,shape=RoundedCornerShape(0.dp),colors=colors,
                contentPadding=PaddingValues(),container={},
            )
        },
    )
}
