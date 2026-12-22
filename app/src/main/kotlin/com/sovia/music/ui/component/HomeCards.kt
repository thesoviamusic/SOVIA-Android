package com.sovia.music.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sovia.music.LocalGridItemSize
import com.sovia.music.R
import com.sovia.music.constants.GridItemSize
import com.sovia.music.ui.theme.globalTextStyle
import com.sovia.music.ui.theme.headingTextStyle
import com.sovia.music.ui.theme.subheadingTextStyle

val HomeContentInset = 36.dp
val HomeCardSpacing = 15.dp
val HomeRowHeight = 54.dp
val HopInCardHeight = 60.dp
const val HomeVideoCardAspect = 314f / 247f
val HomeCardHighlight = RoundedHighlight(
    cornerRadius = HomeCardCornerRadius + 6.dp, spillX = 7.dp, spillY = 7.dp,
)

private fun typography(size: Int, line: Int, weight: FontWeight, tracking: Double) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = tracking.em)

private val labelFace = subheadingTextStyle(typography(16,19,FontWeight.Bold,-0.06))
private val headingFace = headingTextStyle(typography(24,28,FontWeight.Bold,-0.06))
private val titleFace = globalTextStyle(typography(14,17,FontWeight.SemiBold,-0.03))
private val subtitleFace = globalTextStyle(typography(12,15,FontWeight.Medium,-0.02))
private val rankFace = headingTextStyle(TextStyle(fontWeight=FontWeight.Bold,fontSize=22.sp,letterSpacing=(-0.06).em))
private val videoTitleFace = globalTextStyle(typography(15,18,FontWeight.SemiBold,-0.03))
private val videoSubtitleFace = globalTextStyle(typography(13,16,FontWeight.Medium,-0.02))
val HomeLabelStyle: TextStyle get() = labelFace.current()
val HomeTitleStyle: TextStyle get() = headingFace.current()

private fun white(alpha: Float = 1f) = Color.White.copy(alpha = alpha)
private fun coverShape(circular: Boolean): Shape =
    if (circular) CircleShape else RoundedCornerShape(HomeCardCornerRadius)
private fun compactShape() = RoundedCornerShape((HomeCardCornerRadius * 0.65f).coerceIn(0.dp,18.dp))
private val headerPress = RoundedHighlight(cornerRadius=100.dp)
private val rowPress = RoundedHighlight(cornerRadius=22.dp,spillX=8.dp)
private val videoShade = Brush.verticalGradient(
    0f to Color.Black.copy(alpha=0.62f),
    0.24f to Color.Black.copy(alpha=0.34f),
    0.52f to Color.Transparent,
)

@Composable
fun homeRowHeight(): Dp {
    val density = LocalDensity.current
    val textHeight = with(density) { (17f + subtitleFace.current().lineHeight.value).sp.toDp() }
    return maxOf(HomeRowHeight,textHeight + 14.dp)
}

@Composable
fun homeCardSize(): Dp = when (LocalGridItemSize.current) {
    GridItemSize.BIG -> 137.dp
    else -> 104.dp
}

@Composable
private fun CardText(
    value: String, face: TextStyle, tint: Color,
    modifier: Modifier = Modifier, lines: Int = 1, align: TextAlign? = null,
) {
    Text(text=value,style=face,color=tint,maxLines=lines,overflow=TextOverflow.Ellipsis,
        modifier=modifier,textAlign=align)
}

/** Shared artwork surface; callers choose shape, size, shared transition and optional artwork. */
@Composable
private fun CardArtwork(
    url: String?, shape: Shape, extent: Dp, active: Boolean,
    playing: () -> Boolean, modifier: Modifier = Modifier,
    transition: String? = null, custom: (@Composable () -> Unit)? = null,
) {
    val artworkModifier = modifier.size(extent).then(
        if (transition == null) Modifier else Modifier.homeSharedElement(transition,coverUrl=url)
    ).clip(shape).background(BoneColor)
    Box(artworkModifier) {
        if (custom == null) {
            ItemThumbnail(thumbnailUrl=url,isActive=active,isPlaying=playing,
                shape=shape,modifier=Modifier.fillMaxSize())
        } else custom()
    }
}

@Composable
fun HomeSectionTitle(
    title: String, modifier: Modifier = Modifier, label: String? = null,
    thumbnail: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null,
) {
    val touch = if (onClick == null) Modifier else Modifier.clickable(
        interactionSource=null,indication=headerPress,onClick=onClick)
    Row(
        modifier.fillMaxWidth().padding(start=12.dp,end=12.dp,bottom=6.dp)
            .then(touch).padding(horizontal=HomeContentInset-12.dp,vertical=4.dp),
        verticalAlignment=Alignment.CenterVertically,
    ) {
        thumbnail?.let {
            it()
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f,fill=false)) {
            if (label != null) CardText(label,subtitleFace.current(),white(0.45f))
            CardText(title,HomeLabelStyle,white(0.69f))
        }
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(painterResource(R.drawable.ic_chevron_right),null,Modifier.size(18.dp),white(0.55f))
        }
    }
}

@Composable
fun HomeCoverCard(
    title: String, subtitle: String?, thumbnailUrl: String?, modifier: Modifier = Modifier,
    circular: Boolean = false, isActive: Boolean = false, isPlaying: Boolean = false,
    sharedElementKey: String? = null, badges: @Composable RowScope.() -> Unit = {},
    cover: (@Composable (Dp) -> Unit)? = null,
) = HomeCoverCard(title,subtitle,thumbnailUrl,modifier,circular,isActive,{isPlaying},sharedElementKey,badges,cover)

@Composable
fun HomeCoverCard(
    title: String, subtitle: String?, thumbnailUrl: String?, modifier: Modifier = Modifier,
    circular: Boolean = false, isActive: Boolean = false, isPlaying: () -> Boolean,
    sharedElementKey: String? = null, badges: @Composable RowScope.() -> Unit = {},
    cover: (@Composable (Dp) -> Unit)? = null,
) {
    val extent = homeCardSize()
    Column(modifier.width(extent)) {
        val custom: (@Composable () -> Unit)? = if (cover == null) null else { { cover(extent) } }
        CardArtwork(thumbnailUrl,coverShape(circular),extent,isActive,isPlaying,
            transition=sharedElementKey,custom=custom)
        Spacer(Modifier.height(8.dp))
        CardText(title,titleFace.current(),white(0.92f),Modifier.fillMaxWidth(),
            align=if(circular) TextAlign.Center else TextAlign.Start)
        if (!subtitle.isNullOrEmpty()) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                badges()
                CardText(subtitle,subtitleFace.current(),white(0.5f))
            }
        }
    }
}

@Composable
fun HomeVideoCard(
    title: String, subtitle: String?, videoId: String, fallbackThumbnailUrl: String?,
    width: Dp, isActive: Boolean, isPlaying: Boolean, modifier: Modifier = Modifier,
) = HomeVideoCard(title,subtitle,videoId,fallbackThumbnailUrl,width,isActive,{isPlaying},modifier)

@Composable
fun HomeVideoCard(
    title: String, subtitle: String?, videoId: String, fallbackThumbnailUrl: String?,
    width: Dp, isActive: Boolean, isPlaying: () -> Boolean, modifier: Modifier = Modifier,
) {
    val shape = coverShape(false)
    var failed by remember(videoId) { mutableStateOf(false) }
    val image = if (failed) fallbackThumbnailUrl else "https://i.ytimg.com/vi/$videoId/hq720.jpg"
    Box(modifier.width(width).height(width/HomeVideoCardAspect).clip(shape).background(BoneColor)) {
        AsyncImage(model=image,contentDescription=null,contentScale=ContentScale.Crop,
            onError={failed=true},modifier=Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(videoShade))
        PlayingIndicatorBox(isActive=isActive,playWhenReady=isPlaying,
            shape=shape,modifier=Modifier.matchParentSize())
        Column(Modifier.padding(start=18.dp,top=16.dp,end=18.dp)) {
            CardText(title,videoTitleFace.current(),white(),lines=2)
            if (!subtitle.isNullOrEmpty()) {
                Spacer(Modifier.height(5.dp))
                CardText(subtitle,videoSubtitleFace.current(),white(0.72f))
            }
        }
    }
}

@Composable
private fun TrackOptions(action: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).clickable(onClick=action),
        contentAlignment=Alignment.Center,
    ) {
        Box(Modifier.size(24.dp).background(white(0.14f),CircleShape),contentAlignment=Alignment.Center) {
            Icon(painterResource(R.drawable.more_horiz),stringResource(R.string.more_label),
                Modifier.size(17.dp),white(0.85f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeTrackRow(
    thumbnailUrl: String?, title: String, subtitle: String?, isActive: Boolean,
    isPlaying: Boolean, onClick: () -> Unit, onLongClick: () -> Unit,
    onMoreClick: (() -> Unit)?, modifier: Modifier = Modifier, rank: Int? = null,
    coverShape: Shape = RoundedCornerShape((HomeCardCornerRadius*0.56f).coerceIn(0.dp,20.dp)),
    coverModifier: Modifier = Modifier, songId: String? = null,
) = HomeTrackRow(thumbnailUrl,title,subtitle,isActive,{isPlaying},onClick,onLongClick,
    onMoreClick,modifier,rank,coverShape,coverModifier,songId)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeTrackRow(
    thumbnailUrl: String?, title: String, subtitle: String?, isActive: Boolean,
    isPlaying: () -> Boolean, onClick: () -> Unit, onLongClick: () -> Unit,
    onMoreClick: (() -> Unit)?, modifier: Modifier = Modifier, rank: Int? = null,
    coverShape: Shape = RoundedCornerShape((HomeCardCornerRadius*0.56f).coerceIn(0.dp,20.dp)),
    coverModifier: Modifier = Modifier, songId: String? = null,
) {
    Row(
        modifier.height(homeRowHeight()).combinedClickable(
            interactionSource=null,indication=rowPress,onClick=onClick,onLongClick=onLongClick),
        verticalAlignment=Alignment.CenterVertically,
    ) {
        rank?.let {
            Text(it.toString(),style=rankFace.current(),color=white(),maxLines=1,modifier=Modifier.width(37.dp))
        }
        CardArtwork(thumbnailUrl,coverShape,HomeRowHeight,isActive,isPlaying,modifier=coverModifier)
        Column(Modifier.weight(1f).padding(horizontal=13.dp)) {
            TitleWithMarks(text=title,songId=songId,style=titleFace.current().copy(fontSize=15.sp),
                color=white(if(isActive) 1f else 0.92f))
            if (!subtitle.isNullOrEmpty()) CardText(subtitle,subtitleFace.current(),white(0.5f))
        }
        onMoreClick?.let { TrackOptions(it) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeHopInCard(
    title: String, subtitle: String?, thumbnailUrl: String?, isActive: Boolean,
    isPlaying: () -> Boolean, onClick: () -> Unit, onLongClick: () -> Unit,
    modifier: Modifier = Modifier, sharedElementKey: String? = null,
    cover: (@Composable (Dp, Shape) -> Unit)? = null,
) {
    val shape = compactShape()
    Row(
        modifier.height(HopInCardHeight).clip(shape).background(Color(0xFF1A1A1C))
            .combinedClickable(onClick=onClick,onLongClick=onLongClick),
        verticalAlignment=Alignment.CenterVertically,
    ) {
        val custom: (@Composable () -> Unit)? = if(cover==null) null else { {cover(HopInCardHeight,shape)} }
        CardArtwork(thumbnailUrl,shape,HopInCardHeight,isActive,isPlaying,
            transition=sharedElementKey,custom=custom)
        Column(Modifier.weight(1f).padding(horizontal=11.dp)) {
            CardText(title,titleFace.current().copy(fontSize=13.5.sp,lineHeight=16.sp),white(0.94f))
            if (!subtitle.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                CardText(subtitle,subtitleFace.current().copy(fontSize=11.sp,lineHeight=13.sp),white(0.5f))
            }
        }
    }
}

@Composable
private fun LoadingCover(extent: Dp) {
    Column {
        Bone(width=extent,height=extent,shape=coverShape(false))
        Spacer(Modifier.height(8.dp))
        Bone(width=extent*0.62f,height=15.dp)
        Spacer(Modifier.height(3.dp))
        Bone(width=extent*0.28f,height=11.dp)
    }
}

@Composable
fun HomeSectionBones(modifier: Modifier = Modifier) {
    val extent = homeCardSize()
    Column(modifier.fillMaxWidth()) {
        Bone(width=128.dp,height=15.dp,modifier=Modifier.padding(start=HomeContentInset))
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().wrapContentWidth(Alignment.Start,unbounded=true)
                .padding(start=HomeContentInset),
            horizontalArrangement=Arrangement.spacedBy(HomeCardSpacing),
        ) {
            repeat(3) { LoadingCover(extent) }
        }
    }
}

@Composable
fun HomeCompactTopBones(isHopIn: Boolean,modifier: Modifier = Modifier) {
    val shape = compactShape()
    Column(modifier.fillMaxWidth().padding(horizontal=HomeContentInset)) {
        Bone(width=148.dp,height=16.dp)
        Spacer(Modifier.height(14.dp))
        val count = if(isHopIn) 2 else 3
        Column(verticalArrangement=Arrangement.spacedBy(if(isHopIn) 10.dp else 8.dp)) {
            repeat(count) {
                if(isHopIn) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        repeat(2) { Bone(width=154.dp,height=HopInCardHeight,shape=shape,modifier=Modifier.weight(1f)) }
                    }
                } else {
                    Row(Modifier.height(HomeRowHeight),verticalAlignment=Alignment.CenterVertically) {
                        Bone(width=HomeRowHeight,height=HomeRowHeight,shape=shape)
                        Spacer(Modifier.width(13.dp))
                        Column {
                            Bone(width=140.dp,height=14.dp)
                            Spacer(Modifier.height(6.dp))
                            Bone(width=88.dp,height=11.dp)
                        }
                    }
                }
            }
        }
    }
}
