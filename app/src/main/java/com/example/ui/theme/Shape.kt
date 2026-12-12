package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Architectural Monograph Geometry: sharp archival edges & clipped stationery corners
val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(3.dp),
    medium = RoundedCornerShape(4.dp),
    large = CutCornerShape(topEnd = 16.dp, topStart = 2.dp, bottomStart = 2.dp, bottomEnd = 2.dp),
    extraLarge = RoundedCornerShape(2.dp)
)
