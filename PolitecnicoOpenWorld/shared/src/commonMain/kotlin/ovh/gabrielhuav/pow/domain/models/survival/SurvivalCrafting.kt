package ovh.gabrielhuav.pow.domain.models.survival

// Mochila de consumibles guardados y crafteo del botiquín (t09, modo supervivencia). Lo que no sirve en el
// momento (hambre llena, p. ej.) se guarda en vez de perderse; 2 refrescos + 1 pizza = 1 botiquín (+40 HP).
// Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

data class SurvivalPack(
    val pizza: Int = 0,
    val refresco: Int = 0,
    val botiquin: Int = 0,
    val bidones: Int = 0,
    val vendas: Int = 0,
    /** Comida cruda y agua sucia (t16): hay que cocinarlas o hervirlas en una estufa antes de que sirvan. */
    val cruda: Int = 0,
    val sucia: Int = 0,
    /** Chapas de metal (t09): refuerzan una ventana ya tapiada con tablones. */
    val chapas: Int = 0,
    /** Llaves de coche (t80): abren un coche ajeno sin hacerle el puente. */
    val llaves: Int = 0,
    /** Libros de habilidad (t87): al leerlos dan XP a la habilidad más floja. */
    val libros: Int = 0,
    /** Antiséptico (t87, paso 2): limpia una herida sucia o infectada. */
    val antisepticos: Int = 0,
    /** Candados (t87, paso 5): cierran una puerta del campus con más aguante que una barricada de tablones. */
    val candados: Int = 0,
    /** Refacciones de coche (t87, paso 6): reparan el doble que un tablón. */
    val refacciones: Int = 0,
    /** Semillas (t87, paso 6): se plantan en un huerto que da comida cruda. */
    val semillas: Int = 0,
    /** Pilas (t25, pieza 3): recargan la linterna. */
    val pilas: Int = 0,
    /** Mochila equipable (t96): amplía la capacidad y aligera lo que va dentro. Se guarda por nombre. */
    val mochila: BackpackKind = BackpackKind.NINGUNA,
)

object SurvivalCrafting {
    const val MAX_PER_ITEM = 5
    const val KIT_REFRESCOS = 2
    const val KIT_PIZZAS = 1
    const val KIT_HEAL = 40f

    // t61: peso de carga. Además del tope por tipo, la mochila entera no pasa de MAX_WEIGHT (un bidón pesa lo que tres vendas y media).
    const val MAX_WEIGHT = 16.0
    const val WEIGHT_PIZZA = 1.0
    const val WEIGHT_REFRESCO = 1.0
    const val WEIGHT_BOTIQUIN = 1.5
    const val WEIGHT_BIDON = 3.0
    const val WEIGHT_VENDA = 0.5
    const val WEIGHT_CRUDA = 1.0
    const val WEIGHT_SUCIA = 1.0
    const val WEIGHT_CHAPA = 1.5
    const val WEIGHT_LLAVE = 0.2
    const val WEIGHT_LIBRO = 0.8
    const val WEIGHT_ANTISEPTICO = 0.4
    const val WEIGHT_CANDADO = 0.6
    const val WEIGHT_REFACCION = 1.2
    const val WEIGHT_SEMILLA = 0.1
    const val WEIGHT_PILA = 0.1

    fun weightOf(pack: SurvivalPack): Double =
        pack.pizza * WEIGHT_PIZZA + pack.refresco * WEIGHT_REFRESCO + pack.botiquin * WEIGHT_BOTIQUIN +
            pack.bidones * WEIGHT_BIDON + pack.vendas * WEIGHT_VENDA + pack.cruda * WEIGHT_CRUDA + pack.sucia * WEIGHT_SUCIA +
            pack.chapas * WEIGHT_CHAPA + pack.llaves * WEIGHT_LLAVE + pack.libros * WEIGHT_LIBRO + pack.antisepticos * WEIGHT_ANTISEPTICO + pack.candados * WEIGHT_CANDADO + pack.refacciones * WEIGHT_REFACCION + pack.semillas * WEIGHT_SEMILLA + pack.pilas * WEIGHT_PILA

    /** t67: hasta este peso (60 % del máximo) se camina normal; de ahí al máximo se frena hasta [MIN_SPEED_FACTOR]. */
    const val SLOW_FROM_WEIGHT = 9.6
    const val MIN_SPEED_FACTOR = 0.6

    fun speedFactor(weight: Double): Double {
        if (weight <= SLOW_FROM_WEIGHT) return 1.0
        val t = ((weight - SLOW_FROM_WEIGHT) / (MAX_WEIGHT - SLOW_FROM_WEIGHT)).coerceIn(0.0, 1.0)
        return 1.0 - t * (1.0 - MIN_SPEED_FACTOR)
    }

    /** Peso máximo que admite esta mochila (el base más lo que amplía la equipada). */
    fun maxWeightOf(pack: SurvivalPack): Double = BackpackRules.maxWeight(MAX_WEIGHT, pack.mochila)

    private fun fits(pack: SurvivalPack, extra: Double): Boolean = weightOf(pack) + extra <= maxWeightOf(pack)

    /** La mochila ya no admite ni un bidón (el objeto más pesado). */
    fun isHeavy(pack: SurvivalPack): Boolean = weightOf(pack) + WEIGHT_BIDON > maxWeightOf(pack)

    /** t68: no se pudo añadir por el peso (y no porque el tipo ya esté en su tope). */
    fun vendaBlockedByWeight(pack: SurvivalPack): Boolean = pack.vendas < MAX_PER_ITEM && !fits(pack, WEIGHT_VENDA)

    fun bidonBlockedByWeight(pack: SurvivalPack): Boolean = pack.bidones < FuelRules.MAX_CANS && !fits(pack, WEIGHT_BIDON)

    fun canAddVenda(pack: SurvivalPack): Boolean = pack.vendas < MAX_PER_ITEM && fits(pack, WEIGHT_VENDA)

    fun canAddBidon(pack: SurvivalPack): Boolean = pack.bidones < FuelRules.MAX_CANS && fits(pack, WEIGHT_BIDON)

    fun canAddCruda(pack: SurvivalPack): Boolean = pack.cruda < MAX_PER_ITEM && fits(pack, WEIGHT_CRUDA)

    fun canAddSucia(pack: SurvivalPack): Boolean = pack.sucia < MAX_PER_ITEM && fits(pack, WEIGHT_SUCIA)

    fun canAddChapa(pack: SurvivalPack): Boolean = pack.chapas < MAX_PER_ITEM && fits(pack, WEIGHT_CHAPA)

    fun canAddLlave(pack: SurvivalPack): Boolean = pack.llaves < MAX_PER_ITEM && fits(pack, WEIGHT_LLAVE)

    fun canAddLibro(pack: SurvivalPack): Boolean = pack.libros < MAX_PER_ITEM && fits(pack, WEIGHT_LIBRO)

    fun canAddAntiseptico(pack: SurvivalPack): Boolean = pack.antisepticos < MAX_PER_ITEM && fits(pack, WEIGHT_ANTISEPTICO)

    fun canAddCandado(pack: SurvivalPack): Boolean = pack.candados < MAX_PER_ITEM && fits(pack, WEIGHT_CANDADO)

    fun canAddRefaccion(pack: SurvivalPack): Boolean = pack.refacciones < MAX_PER_ITEM && fits(pack, WEIGHT_REFACCION)

    fun canAddSemilla(pack: SurvivalPack): Boolean = pack.semillas < MAX_PER_ITEM && fits(pack, WEIGHT_SEMILLA)

    fun canAddPila(pack: SurvivalPack): Boolean = pack.pilas < MAX_PER_ITEM && fits(pack, WEIGHT_PILA)

    /** Hambre o sed en este valor o menos: el botín se consume al recogerlo; si no, va a la mochila. */
    const val USE_NOW_THRESHOLD = 60.0

    /** ¿Vale la pena usar el consumible YA? (la tienda usa otra regla: cualquier cambio cuenta). */
    fun worthUsingNow(item: SurvivalItem, needs: SurvivalNeeds, infection: InfectionState): Boolean = when (item) {
        SurvivalItem.PIZZA -> needs.hunger <= USE_NOW_THRESHOLD
        SurvivalItem.REFRESCO -> needs.thirst <= USE_NOW_THRESHOLD
        SurvivalItem.SUERO -> infection.infected
        SurvivalItem.TABLONES -> false
    }

    fun canCraftKit(pack: SurvivalPack): Boolean =
        pack.refresco >= KIT_REFRESCOS && pack.pizza >= KIT_PIZZAS && pack.botiquin < MAX_PER_ITEM

    fun craftKit(pack: SurvivalPack): SurvivalPack? =
        if (canCraftKit(pack)) {
            pack.copy(pizza = pack.pizza - KIT_PIZZAS, refresco = pack.refresco - KIT_REFRESCOS, botiquin = pack.botiquin + 1)
        } else null

    fun useKit(pack: SurvivalPack): SurvivalPack? =
        if (pack.botiquin > 0) pack.copy(botiquin = pack.botiquin - 1) else null

    /** Guarda un consumible; null si no se guarda (tipo sin lugar en la mochila o mochila llena de ese tipo). */
    fun store(pack: SurvivalPack, item: SurvivalItem): SurvivalPack? = when (item) {
        SurvivalItem.PIZZA -> if (pack.pizza < MAX_PER_ITEM && fits(pack, WEIGHT_PIZZA)) pack.copy(pizza = pack.pizza + 1) else null
        SurvivalItem.REFRESCO -> if (pack.refresco < MAX_PER_ITEM && fits(pack, WEIGHT_REFRESCO)) pack.copy(refresco = pack.refresco + 1) else null
        else -> null
    }

    /**
     * t71: un guardado anterior al límite de peso puede traer más de [MAX_WEIGHT]. Se quita, de lo que sobra, el objeto
     * más ligero que baste para quedar dentro del límite; si ninguno basta solo, el más pesado, y se repite. Así un
     * exceso pequeño cuesta una venda y no un bidón.
     */
    fun fitToWeight(pack: SurvivalPack): SurvivalPack {
        var p = pack
        while (weightOf(p) > maxWeightOf(p)) {
            val excess = weightOf(p) - maxWeightOf(p)
            val options = ArrayList<Pair<Double, SurvivalPack>>(5)
            if (p.vendas > 0) options.add(WEIGHT_VENDA to p.copy(vendas = p.vendas - 1))
            if (p.pizza > 0) options.add(WEIGHT_PIZZA to p.copy(pizza = p.pizza - 1))
            if (p.refresco > 0) options.add(WEIGHT_REFRESCO to p.copy(refresco = p.refresco - 1))
            if (p.botiquin > 0) options.add(WEIGHT_BOTIQUIN to p.copy(botiquin = p.botiquin - 1))
            if (p.bidones > 0) options.add(WEIGHT_BIDON to p.copy(bidones = p.bidones - 1))
            if (p.cruda > 0) options.add(WEIGHT_CRUDA to p.copy(cruda = p.cruda - 1))
            if (p.sucia > 0) options.add(WEIGHT_SUCIA to p.copy(sucia = p.sucia - 1))
            if (p.libros > 0) options.add(WEIGHT_LIBRO to p.copy(libros = p.libros - 1))
            if (p.antisepticos > 0) options.add(WEIGHT_ANTISEPTICO to p.copy(antisepticos = p.antisepticos - 1))
            if (p.candados > 0) options.add(WEIGHT_CANDADO to p.copy(candados = p.candados - 1))
            if (p.refacciones > 0) options.add(WEIGHT_REFACCION to p.copy(refacciones = p.refacciones - 1))
            if (p.semillas > 0) options.add(WEIGHT_SEMILLA to p.copy(semillas = p.semillas - 1))
            if (p.pilas > 0) options.add(WEIGHT_PILA to p.copy(pilas = p.pilas - 1))
            if (options.isEmpty()) return p
            val enough = options.filter { it.first >= excess }.minByOrNull { it.first }
            p = (enough ?: options.maxByOrNull { it.first }!!).second
        }
        return p
    }
    /** Valores de un guardado (viejo o editado a mano) dentro de rango. */
    fun sanitized(pack: SurvivalPack): SurvivalPack = fitToWeight(SurvivalPack(
        pack.pizza.coerceIn(0, MAX_PER_ITEM), pack.refresco.coerceIn(0, MAX_PER_ITEM), pack.botiquin.coerceIn(0, MAX_PER_ITEM),
        pack.bidones.coerceIn(0, FuelRules.MAX_CANS), pack.vendas.coerceIn(0, MAX_PER_ITEM),
        pack.cruda.coerceIn(0, MAX_PER_ITEM), pack.sucia.coerceIn(0, MAX_PER_ITEM), pack.chapas.coerceIn(0, MAX_PER_ITEM),
        pack.llaves.coerceIn(0, MAX_PER_ITEM), pack.libros.coerceIn(0, MAX_PER_ITEM), pack.antisepticos.coerceIn(0, MAX_PER_ITEM), pack.candados.coerceIn(0, MAX_PER_ITEM), pack.refacciones.coerceIn(0, MAX_PER_ITEM), pack.semillas.coerceIn(0, MAX_PER_ITEM), pack.pilas.coerceIn(0, MAX_PER_ITEM),
        pack.mochila,
    ))
}
