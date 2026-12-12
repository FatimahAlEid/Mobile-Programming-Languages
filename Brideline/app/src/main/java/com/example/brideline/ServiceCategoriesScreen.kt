package com.example.brideline.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.brideline.ui.components.BrideBottomNavigationBar
import com.example.brideline.ui.theme.BridelineTheme

private val RosePrimary = Color(0xFFD2647D)
private val SoftRoseTint = Color(0xFFF7E4E8)
private val CardRoseBg = Color(0xFFF9E6EA)
private val CardRoseBorder = Color(0xFFE9BCC6)
private val ScreenBg = Color(0xFFF9F5F6)
private val DarkText = Color(0xFF2B1E22)
private val MutedText = Color(0xFF6E5A60)

enum class CategoryGraphicType {
    HAIR,
    MAKEUP,
    VENUES,
    DESIGNERS,
    FLOWERS,
    DJS
}

data class WeddingCategoryCardData(
    val routeKey: String,
    val title: String,
    val subtitle: String,
    val graphicType: CategoryGraphicType
)

@Composable
fun ServiceCategoriesScreen(
    onBackClick: () -> Unit = {},
    onCategoryClick: (String) -> Unit = {},
    onSeeAllClick: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateServices: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    val allCategories = remember {
        listOf(
            WeddingCategoryCardData(
                routeKey = "browse_hair",
                title = "Hair Stylists",
                subtitle = "Bridal hair looks",
                graphicType = CategoryGraphicType.HAIR
            ),
            WeddingCategoryCardData(
                routeKey = "browse_makeup",
                title = "Makeup Experts",
                subtitle = "Beauty and glam",
                graphicType = CategoryGraphicType.MAKEUP
            ),
            WeddingCategoryCardData(
                routeKey = "browse_venues",
                title = "Venues &\nDecorations",
                subtitle = "Spaces and styling",
                graphicType = CategoryGraphicType.VENUES
            ),
            WeddingCategoryCardData(
                routeKey = "browse_designers",
                title = "Designers &\nBoutiques",
                subtitle = "Dresses and fashion",
                graphicType = CategoryGraphicType.DESIGNERS
            ),
            WeddingCategoryCardData(
                routeKey = "browse_flowers",
                title = "Flowers",
                subtitle = "Bouquets and décor",
                graphicType = CategoryGraphicType.FLOWERS
            ),
            WeddingCategoryCardData(
                routeKey = "browse_djs",
                title = "DJs",
                subtitle = "Music and\nentertainment",
                graphicType = CategoryGraphicType.DJS
            )
        )
    }

    val displayedCategories = remember(searchQuery, allCategories) {
        if (searchQuery.isBlank()) {
            allCategories
        } else {
            allCategories.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.subtitle.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ScreenBg,
        bottomBar = {
            BrideBottomNavigationBar(
                selectedTabIndex = 1,
                onHomeClick = onNavigateHome,
                onServicesClick = onNavigateServices,
                onProfileClick = onNavigateProfile
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Wedding Services",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Search for a service",
                            fontSize = 14.sp,
                            color = MutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MutedText
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SoftRoseTint,
                        unfocusedContainerColor = SoftRoseTint,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = DarkText,
                        unfocusedTextColor = DarkText
                    )
                )

                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SoftRoseTint)
                        .clickable { searchQuery = "" },
                    contentAlignment = Alignment.Center
                ) {
                    FilterLinesIcon(tint = RosePrimary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Browse by category",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                Text(
                    text = "See all",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = RosePrimary,
                    modifier = Modifier.clickable {
                        searchQuery = ""
                        onSeeAllClick()
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(start = 2.dp, end = 2.dp, bottom = 14.dp)
            ) {
                items(displayedCategories, key = { it.routeKey }) { item ->
                    CategoryGridCard(
                        item = item,
                        onClick = { onCategoryClick(item.routeKey) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterLinesIcon(tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()

        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.25f),
            end = Offset(w * 0.88f, h * 0.25f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.25f, h * 0.50f),
            end = Offset(w * 0.75f, h * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.38f, h * 0.75f),
            end = Offset(w * 0.62f, h * 0.75f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun CategoryGraphicBadge(
    type: CategoryGraphicType,
    tint: Color = RosePrimary
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(
                width = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            when (type) {
                CategoryGraphicType.HAIR -> {
                    // Scissors for Hair Stylists
                    drawCircle(
                        color = tint,
                        radius = w * 0.14f,
                        center = Offset(w * 0.28f, h * 0.74f),
                        style = stroke
                    )
                    drawCircle(
                        color = tint,
                        radius = w * 0.14f,
                        center = Offset(w * 0.72f, h * 0.74f),
                        style = stroke
                    )
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.36f, h * 0.62f),
                        end = Offset(w * 0.74f, h * 0.20f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.64f, h * 0.62f),
                        end = Offset(w * 0.26f, h * 0.20f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                CategoryGraphicType.MAKEUP -> {
                    // Lipstick silhouette for Makeup Experts
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.28f, h * 0.50f),
                        size = Size(w * 0.44f, h * 0.36f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = stroke
                    )
                    val tipPath = Path().apply {
                        moveTo(w * 0.35f, h * 0.50f)
                        lineTo(w * 0.35f, h * 0.24f)
                        lineTo(w * 0.63f, h * 0.14f)
                        lineTo(w * 0.63f, h * 0.50f)
                        close()
                    }
                    drawPath(path = tipPath, color = tint, style = stroke)
                }

                CategoryGraphicType.VENUES -> {
                    // Venue building with windows
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.22f, h * 0.16f),
                        size = Size(w * 0.56f, h * 0.70f),
                        cornerRadius = CornerRadius(5f, 5f),
                        style = stroke
                    )
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.38f, h * 0.36f),
                        end = Offset(w * 0.44f, h * 0.36f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.56f, h * 0.36f),
                        end = Offset(w * 0.62f, h * 0.36f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.38f, h * 0.56f),
                        end = Offset(w * 0.44f, h * 0.56f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.56f, h * 0.56f),
                        end = Offset(w * 0.62f, h * 0.56f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                CategoryGraphicType.DESIGNERS -> {
                    // Bridal dress silhouette
                    val dressPath = Path().apply {
                        moveTo(w * 0.36f, h * 0.18f)
                        lineTo(w * 0.64f, h * 0.18f)
                        lineTo(w * 0.58f, h * 0.42f)
                        lineTo(w * 0.80f, h * 0.84f)
                        lineTo(w * 0.20f, h * 0.84f)
                        lineTo(w * 0.42f, h * 0.42f)
                        close()
                    }
                    drawPath(path = dressPath, color = tint, style = stroke)
                }

                CategoryGraphicType.FLOWERS -> {
                    // 4-petal flower
                    val r = w * 0.18f
                    drawCircle(color = tint, radius = r, center = Offset(w * 0.50f, h * 0.28f), style = stroke)
                    drawCircle(color = tint, radius = r, center = Offset(w * 0.50f, h * 0.72f), style = stroke)
                    drawCircle(color = tint, radius = r, center = Offset(w * 0.28f, h * 0.50f), style = stroke)
                    drawCircle(color = tint, radius = r, center = Offset(w * 0.72f, h * 0.50f), style = stroke)
                    drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.50f))
                }

                CategoryGraphicType.DJS -> {
                    // Music note for DJs
                    drawCircle(
                        color = tint,
                        radius = w * 0.13f,
                        center = Offset(w * 0.32f, h * 0.74f),
                        style = stroke
                    )
                    drawCircle(
                        color = tint,
                        radius = w * 0.13f,
                        center = Offset(w * 0.72f, h * 0.66f),
                        style = stroke
                    )
                    val notePath = Path().apply {
                        moveTo(w * 0.45f, h * 0.74f)
                        lineTo(w * 0.45f, h * 0.24f)
                        lineTo(w * 0.85f, h * 0.16f)
                        lineTo(w * 0.85f, h * 0.66f)
                    }
                    drawPath(path = notePath, color = tint, style = stroke)
                }
            }
        }
    }
}

@Composable
private fun CategoryGridCard(
    item: WeddingCategoryCardData,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(162.dp)
            .border(1.dp, CardRoseBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardRoseBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            CategoryGraphicBadge(type = item.graphicType)

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = item.subtitle,
                fontSize = 11.sp,
                color = MutedText,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = RosePrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ServiceCategoriesScreenPreview() {
    BridelineTheme {
        ServiceCategoriesScreen()
    }
}