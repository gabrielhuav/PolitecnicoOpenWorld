package ovh.gabrielhuav.pow.features.map_exterior.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import ovh.gabrielhuav.pow.domain.models.survival.FoodSale
import ovh.gabrielhuav.pow.domain.models.survival.StreetFood
import ovh.gabrielhuav.pow.domain.models.survival.StreetFoodRules
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.nameRes
import ovh.gabrielhuav.pow.platform.imagen.rememberIcono
import ovh.gabrielhuav.pow.shared.recursos.*

/** Menú del puesto de la calle [stall] (modelo 3D). Lo que no se pudo vender se explica aquí mismo: los avisos del mapa quedan detrás. */
@Composable
fun StreetFoodDialog(stall: String, money: Int, survivalMode: Boolean, onBuy: (StreetFood) -> FoodSale, onDismiss: () -> Unit) {
    var last by remember(stall) { mutableStateOf(FoodSale.SOLD) }
    val problem = when (last) {
        FoodSale.NO_MONEY -> Res.string.survival_no_money
        FoodSale.NOT_NEEDED -> if (survivalMode) Res.string.survival_not_needed else Res.string.food_health_full
        FoodSale.BLACKOUT -> Res.string.survival_blackout_shop
        FoodSale.SOLD, FoodSale.CLOSED -> null
    }
    // El dinero y el motivo van fijos: con la pantalla acostada la lista no cabe y el motivo quedaría fuera de la vista.
    val pinned: @Composable ColumnScope.() -> Unit = {
        Text(stringResource(Res.string.food_money, money), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            stringResource(problem ?: Res.string.food_hint),
            color = if (problem == null) Color.LightGray else Color(0xFFFF8A80),
            fontSize = 16.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
    VendorMenuFrame(stringResource(Res.string.food_title), onDismiss, pinned) {
        for (food in StreetFoodRules.menuOf(stall)) {
            VendorItemRow(
                image = rememberIcono(food.icon),
                name = stringResource(food.nameRes),
                description = benefit(food, survivalMode),
                price = "$" + food.price,
                onClick = { last = onBuy(food) },
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun benefit(food: StreetFood, survivalMode: Boolean): String = when {
    !survivalMode -> stringResource(Res.string.food_gives_health, food.health.toInt())
    food.thirst > 0.0 -> stringResource(Res.string.food_gives_both, food.hunger.toInt(), food.thirst.toInt(), food.health.toInt())
    else -> stringResource(Res.string.food_gives_hunger, food.hunger.toInt(), food.health.toInt())
}
