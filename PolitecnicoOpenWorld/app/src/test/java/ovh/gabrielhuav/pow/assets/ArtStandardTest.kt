package ovh.gabrielhuav.pow.assets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.interior.FurnitureKind
import ovh.gabrielhuav.pow.domain.models.survival.LootKind
import ovh.gabrielhuav.pow.domain.models.survival.StreetFood
import ovh.gabrielhuav.pow.ui.components.IconoPow
import java.io.File

/**
 * Medidas del estándar de arte (README for IAS/15_ESTANDAR_ARTE.md). Las listas de excepciones son el arte
 * anterior al estándar: se comparan por igualdad para que no entre nada nuevo ni se quede lo ya corregido.
 */
class ArtStandardTest {

    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull(File::isDirectory) ?: error("No se encontró app/src/main/assets")

    private data class Art(val path: String, val width: Int, val height: Int, val bytes: Long) {
        val folder = path.substringBeforeLast('/')
        val size = width to height
    }

    private fun art(root: String): List<Art> = File(assets, root).walkTopDown()
        .filter { it.extension == "webp" }
        .map { file ->
            val (w, h) = webpSize(file)
            Art(file.relativeTo(assets).invariantSeparatorsPath, w, h, file.length())
        }
        .toList()
        .also { assertTrue("No hay imágenes en $root", it.isNotEmpty()) }

    /** Ancho y alto de la cabecera WebP, en sus tres variantes. */
    private fun webpSize(file: File): Pair<Int, Int> {
        val b = file.inputStream().use { input -> ByteArray(HEADER_BYTES).also { input.read(it) } }
        fun at(i: Int) = b[i].toInt() and 0xFF
        return when (val chunk = String(b, 12, 4, Charsets.US_ASCII)) {
            "VP8X" -> (at(24) or (at(25) shl 8) or (at(26) shl 16)) + 1 to (at(27) or (at(28) shl 8) or (at(29) shl 16)) + 1
            "VP8 " -> ((at(26) or (at(27) shl 8)) and 0x3FFF) to ((at(28) or (at(29) shl 8)) and 0x3FFF)
            "VP8L" -> {
                val bits = at(21) or (at(22) shl 8) or (at(23) shl 16) or (at(24) shl 24)
                (bits and 0x3FFF) + 1 to ((bits ushr 14) and 0x3FFF) + 1
            }
            else -> error("${file.path}: no es un WebP conocido ($chunk)")
        }
    }

    private fun List<Art>.names() = map { it.path.substringAfterLast('/') }.toSet()

    @Test
    fun `las vinetas miden 1920x1080 y pesan 500 KB o menos`() {
        val panels = art("STORY/INTRO")
        assertEquals(emptySet<String>(), panels.filter { it.size != 1920 to 1080 }.names())
        assertEquals(
            setOf(
                "IntroPOW2.webp", "IntroPOW14.webp", "IntroPOW15.webp", "IntroPOW15Girl.webp",
                "IntroPOW15Robot.webp",
            ),
            panels.filter { it.bytes > 500_000 }.names(),
        )
    }

    @Test
    fun `cada personaje isometrico tiene 40 cuadros de 193x249`() {
        val frames = art("SPRITES").filter {
            it.path.contains("Iso/") && !it.path.contains("VEHICLES/") && !it.path.endsWith("_sheet.webp")
        }
        assertEquals(emptyList<Art>(), frames.filter { it.size != 193 to 249 })
        val perCharacter = frames.groupingBy { it.folder.substringBeforeLast('/') }.eachCount()
        assertEquals(emptyMap<String, Int>(), perCharacter.filterValues { it != 40 })
    }

    @Test
    fun `las hojas isometricas unicas miden 1552x1250`() {
        val sheets = art("SPRITES").filter { it.path.contains("/Iso/") && it.path.endsWith("_sheet.webp") }
        assertEquals(emptyList<Art>(), sheets.filter { it.size != 1552 to 1250 })
    }

    @Test
    fun `cada vehiculo isometrico tiene cinco vistas de 384 de ancho`() {
        val models = art("SPRITES/VEHICLES/Iso").groupBy { it.folder }
        val views = setOf("n.webp", "ne.webp", "e.webp", "se.webp", "s.webp")
        assertEquals(emptySet<String>(), models.filterValues { it.names() != views }.keys)
        assertEquals(emptyList<Art>(), models.values.flatten().filter { it.width != 384 })
    }

    @Test
    fun `los personajes 2D usan cuadros de 512x512`() {
        val action = Regex("(.*?)/?(Idle|Walk|Run|Special|Talk)")
        val legacy = art("SPRITES")
            .filter { !it.path.contains("Iso/") && !it.path.contains("/NPCS/") && it.size != 512 to 512 }
            .mapNotNull { action.matchEntire(it.folder)?.groupValues?.get(1)?.substringAfterLast('/') }
            .toSet()
        assertEquals(setOf("Granaderos", "Paramedico", "PepeRey", "ReyBromas", "lazaro"), legacy)
    }

    @Test
    fun `los objetos de campana miden 256x256`() {
        assertEquals(
            setOf("lata_apestosa.webp", "mochila_prankedy.webp"),
            art("CAMPAIGN").filter { it.size != 256 to 256 }.names(),
        )
    }

    @Test
    fun `cada objeto del mapa tiene su dibujo de 256x256`() {
        val objects = art("SPRITES/OBJECTS")
        val sinDibujo = setOf(LootKind.EDIFICIO, LootKind.COCHE, LootKind.CADAVER)
        assertEquals(LootKind.entries.minus(sinDibujo).map { "${it.name.lowercase()}.webp" }.toSet() + "botiquin.webp", objects.names())
        assertEquals(emptyList<Art>(), objects.filter { it.size != 256 to 256 })
    }

    @Test
    fun `cada icono de la interfaz tiene su dibujo de 192x192 y no sobra ninguno`() {
        val icons = art("SPRITES/ICONS")
        // Los .svg son los NPC del mapa web: `drawableName` de NpcType.
        val npc = setOf("SPRITES/ICONS/ic_npc_car.svg", "SPRITES/ICONS/ic_npc_person.svg")
        val enDisco = File(assets, "SPRITES/ICONS").walkTopDown().filter(File::isFile).map { it.relativeTo(assets).invariantSeparatorsPath }.toSet()
        assertEquals((IconoPow.entries.map { it.ruta } + StreetFood.entries.map { it.icon }).toSet() + npc, enDisco)
        assertEquals(emptyList<Art>(), icons.filter { it.size != 192 to 192 })
        assertEquals(emptyList<Art>(), icons.filter { it.bytes > 20_000 })
    }

    /** Un icono que ninguna pantalla pide solo engorda la app; una ruta escrita a mano puede no existir. */
    @Test
    fun `cada icono lo pide alguna pantalla y ninguna ruta a mano falla`() {
        val raiz = assets.absoluteFile.resolve("../../../..")
        val codigo = listOf("app/src/main/java", "shared/src/commonMain/kotlin").flatMap { carpeta ->
            File(raiz, carpeta).walkTopDown().filter { it.extension == "kt" }.map { it.readText() }.toList()
        }.joinToString("\n")
        assertEquals(emptyList<IconoPow>(), IconoPow.entries.filterNot { Regex("IconoPow\\.${it.name}\\b").containsMatchIn(codigo) })
        val aMano = Regex("SPRITES/ICONS/\\w+\\.(?:webp|png|svg)").findAll(codigo).map { it.value }.toSet()
        assertEquals(emptyList<String>(), aMano.filterNot { File(assets, it).isFile })
    }

    @Test
    fun `cada mueble tiene su dibujo con el ancho de su base`() {
        val dobles = setOf("cama.webp", "mesa.webp", "mostrador.webp", "camilla.webp")
        val furniture = art("SPRITES/FURNITURE")
        assertEquals(FurnitureKind.entries.map { "${it.name.lowercase()}.webp" }.toSet(), furniture.names())
        assertEquals(emptyList<Art>(), furniture.filter { it.width != if (it.path.substringAfterLast('/') in dobles) 240 else 160 })
    }

    @Test
    fun `los fondos de interior miden de 1350 a 1536 y pesan 1,5 MB o menos`() {
        val out = art("INTERIORS").filter { maxOf(it.width, it.height) !in 1350..1536 || it.bytes > 1_500_000 }
        assertEquals(
            setOf(
                "ENCB_lobby.webp", "z_biblioteca.webp", "z_cafeteria.webp", "z_canchas_futbol.webp",
                "z_edificio.webp", "z_estacionamiento.webp", "z_palapas.webp", "za_cafeteria.webp",
                "za_canchas_futbol.webp", "za_edificio.webp", "za_estacionamiento.webp", "za_palapas.webp",
            ),
            out.names(),
        )
    }

    private companion object {
        const val HEADER_BYTES = 30
    }
}
