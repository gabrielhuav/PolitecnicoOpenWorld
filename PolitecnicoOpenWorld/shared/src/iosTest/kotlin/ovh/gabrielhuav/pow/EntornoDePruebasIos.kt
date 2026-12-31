package ovh.gabrielhuav.pow

import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.value
import ovh.gabrielhuav.pow.platform.assets.AssetsDeBundle
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import platform.darwin.KERN_SUCCESS
import platform.darwin.TASK_VM_INFO
import platform.darwin.mach_task_self_
import platform.darwin.task_info
import platform.darwin.task_vm_info
import platform.posix.usleep

/**
 * Los assets DE VERDAD para las pruebas de iOS.
 *
 * El ejecutable de pruebas (`shared/build/bin/iosSimulatorArm64/debugTest/test.kexe`) no es una app y
 * no lleva assets dentro; el simulador sí puede leer la carpeta del proyecto. Se busca desde donde
 * está el ejecutable, y si no aparece la prueba FALLA: saltársela en silencio sería peor que no tenerla.
 */
internal fun instalarAssetsDelProyecto() {
    PowAssets.instalar(AssetsDeBundle(raiz = "../../../../../app/src/main/assets"))
    check(PowAssets.existe("STREETFIGHTER/DATA/sf_template.json")) {
        "No encuentro app/src/main/assets desde el ejecutable de pruebas: ¿cambió la carpeta build/bin de :shared?"
    }
}

/**
 * Memoria de este proceso en MB, la misma cuenta (`phys_footprint`) con la que iOS decide cerrar una app.
 */
@OptIn(ExperimentalForeignApi::class)
internal fun memoriaEnMb(): Long = memScoped {
    val info = alloc<task_vm_info>()
    val cuenta = alloc<UIntVar>()
    cuenta.value = (sizeOf<task_vm_info>() / sizeOf<UIntVar>()).toUInt()
    val resultado = task_info(mach_task_self_, TASK_VM_INFO.toUInt(), info.ptr.reinterpret(), cuenta.ptr)
    check(resultado == KERN_SUCCESS) { "task_info falló: $resultado" }
    info.phys_footprint.toLong() / (1024 * 1024)
}

/** Pasa el recolector y espera a que se liberen los buffers de Skia (los suelta un hilo aparte). */
@OptIn(NativeRuntimeApi::class)
internal fun soltarMemoria() {
    repeat(3) {
        GC.collect()
        usleep(50_000u)
    }
}
