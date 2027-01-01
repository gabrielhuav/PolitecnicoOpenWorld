// Los dos mapas vistos desde arriba del mundo 3D: sombra corrida según el sol, y luz de noche con lo oscuro al pie de las cosas.
// Es Sombras3d.kt del juego pasado a WebGL: mismos sombreadores, mismos números. Si cambia allá, cambia aquí.
const N = 4, LADO = 64, CERCA = 40, MARGEN = 4, { max, min, abs, floor } = Math;
export const VUELTA = N * LADO, ORILLA = [64, 92];
const LADEO = [[0.46, 0], [-0.23, 0.40], [-0.23, -0.40]];
/** ¿El poste de este lugar ya es de luz blanca? */
export const blanca = (x, z) => ((floor(x * 0.7) * 31 + floor(z * 0.7) * 17) & 3) === 0;

export class Sombras {
  /** [m] = motor Ligero (da programas, zonas, faroles y dibujo suelto). */
  constructor(m, { sol = 1024, piso = 512, porCuadro = 2, giro = 0.02 } = {}) {
    Object.assign(this, { m, sol, piso, porCuadro, giro, kx: 0, kz: 0, presencia: 0, pintados: 0 });
    const gl = m.gl; this.crudo = sol / N + MARGEN * 2;
    this.texSol = this.textura(sol, true); this.fboSol = this.destino(this.texSol); this.texPiso = this.textura(piso, true); this.fboPiso = this.destino(this.texPiso);
    this.texCrudo = this.textura(this.crudo, false); this.fboCrudo = this.destino(this.texCrudo);
    const r = gl.createRenderbuffer(); gl.bindRenderbuffer(gl.RENDERBUFFER, r); gl.renderbufferStorage(gl.RENDERBUFFER, gl.DEPTH_COMPONENT16, this.crudo, this.crudo);
    gl.framebufferRenderbuffer(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.RENDERBUFFER, r);
    this.sirve = gl.checkFramebufferStatus(gl.FRAMEBUFFER) === gl.FRAMEBUFFER_COMPLETE;
    gl.clearColor(0, 0, 0, 0);
    for (const f of [this.fboSol, this.fboPiso, this.fboCrudo]) { gl.bindFramebuffer(gl.FRAMEBUFFER, f); gl.clear(gl.COLOR_BUFFER_BIT); }
    gl.bindFramebuffer(gl.FRAMEBUFFER, null);
    this.todo();
  }

  /** Todo lo pintado dejó de valer: llegaron zonas o texturas. */
  todo() { this.mosaicos = Array.from({ length: N * N }, () => ({ ix: NaN, iz: NaN, hay: false, faltaSol: true, faltaPiso: true, kx: 0, kz: 0 })); this.presencia = 0; }

  textura(lado, repetir) {
    const gl = this.m.gl, t = gl.createTexture(), w = repetir ? gl.REPEAT : gl.CLAMP_TO_EDGE;
    gl.bindTexture(gl.TEXTURE_2D, t); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, lado, lado, 0, gl.RGBA, gl.UNSIGNED_BYTE, null);
    for (const [a, v] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, w], [gl.TEXTURE_WRAP_T, w]]) gl.texParameteri(gl.TEXTURE_2D, a, v);
    return t;
  }

  destino(t) {
    const gl = this.m.gl, f = gl.createFramebuffer();
    gl.bindFramebuffer(gl.FRAMEBUFFER, f); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, t, 0);
    return f;
  }

  /** [deGolpe] = pintar todo lo que falte en este cuadro: para las capturas. */
  actualizar(x, z, amb, dt, deGolpe = false) {
    if (!this.sirve) return;
    this.kx = amb.dir[0] / amb.dir[1]; this.kz = amb.dir[2] / amb.dir[1];
    const bx = floor(x / LADO + 0.5) - N / 2, bz = floor(z / LADO + 0.5) - N / 2;
    let quedan = deGolpe ? 99 : this.porCuadro, cerca = true;
    for (;;) {
      let mejor = null, valor = Infinity;
      for (let i = 0; i < N; i++) for (let j = 0; j < N; j++) {
        const ix = bx + i, iz = bz + j, m = this.mosaicos[(iz & (N - 1)) * N + (ix & (N - 1))];
        if (m.ix !== ix || m.iz !== iz) Object.assign(m, { ix, iz, hay: false, faltaSol: true, faltaPiso: true });
        const dx = max(0, ix * LADO - x, x - (ix + 1) * LADO), dz = max(0, iz * LADO - z, z - (iz + 1) * LADO), d = dx * dx + dz * dz;
        const atraso = max(abs(m.kx - this.kx), abs(m.kz - this.kz));
        if (m.hay && atraso > 0.25) { m.hay = false; m.faltaSol = true; }
        if (!m.hay && d < CERCA * CERCA) cerca = false;
        const v = !m.hay ? d : m.faltaSol || m.faltaPiso ? 1e6 + d : atraso > this.giro ? 2e6 - atraso * 1e5 : Infinity;
        if (v < valor) { valor = v; mejor = m; }
      }
      if (!mejor || quedan-- <= 0) break;
      this.pintar(mejor); cerca = true;
    }
    this.presencia = deGolpe ? 1 : cerca ? min(1, this.presencia + dt * 2.5) : max(0, this.presencia - dt * 6);
  }

  pintar(m) {
    const gl = this.m.gl, cx = (m.ix + 0.5) * LADO, cz = (m.iz + 0.5) * LADO, medio = LADO / 2 * this.crudo / (this.crudo - MARGEN * 2), p = this.m.p;
    gl.disable(gl.CULL_FACE); gl.disable(gl.BLEND); gl.disable(gl.POLYGON_OFFSET_FILL); gl.disable(gl.STENCIL_TEST); gl.activeTexture(gl.TEXTURE0); gl.clearColor(0, 0, 0, 0);
    const crudo = () => { gl.bindFramebuffer(gl.FRAMEBUFFER, this.fboCrudo); gl.viewport(0, 0, this.crudo, this.crudo); gl.depthMask(true); };
    const todo = (kx, kz, abajo, alto, copas) => {
      for (const [q, capas] of [[p.mosaico, [2, 5, 7, 8, 12]], [p.mosaicoHueco, copas ? [3, 9, 10] : [3, 10]]]) {
        gl.useProgram(q.id); gl.uniform4f(q.u('u_corre'), kx, kz, 1 / medio, 0); gl.uniform2f(q.u('u_rango'), 1 + abajo * 2 / alto, 2 / alto); gl.uniform1i(q.u('u_tex'), 0);
        this.capas(q, cx, cz, medio, kx, kz, capas);
      }
    };
    if (!m.hay || m.faltaSol || m.kx !== this.kx || m.kz !== this.kz) {
      crudo(); gl.enable(gl.DEPTH_TEST); gl.depthFunc(gl.LEQUAL); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
      todo(this.kx, this.kz, 0.26, 40, true); this.junta(p.juntaSol, this.fboSol, this.sol, m, 1); m.kx = this.kx; m.kz = this.kz;
    }
    if (!m.hay || m.faltaPiso) {
      crudo(); gl.clear(gl.COLOR_BUFFER_BIT); gl.disable(gl.DEPTH_TEST); gl.colorMask(false, false, false, true);
      for (const [a, b] of LADEO) todo(a, b, 0.16, 1.3, false);
      gl.colorMask(true, true, true, false); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE);
      const q = p.derrame; gl.useProgram(q.id); gl.uniform1i(q.u('u_tex'), 0); gl.uniform4f(q.u('u_corre'), 0, 0, 1 / medio, 0); this.capas(q, cx, cz, medio, 0, 0, [2, 7, 12]);
      this.faroles(cx, cz, medio);
      gl.disable(gl.BLEND); gl.colorMask(true, true, true, true);
      this.junta(p.juntaPiso, this.fboPiso, this.piso, m, 1.25);
    }
    m.hay = true; m.faltaSol = m.faltaPiso = false; this.pintados++;
    gl.enable(gl.DEPTH_TEST); gl.bindFramebuffer(gl.FRAMEBUFFER, null);
  }

  capas(q, cx, cz, medio, kx, kz, cuales) {
    const gl = this.m.gl;
    for (const c of cuales) {
      const t = c >= 8 && c <= 10 ? this.m.objetos : c === 7 ? this.m.fachadas : c === 12 ? this.m.barrio : this.m.atlas;
      if (!t) continue;
      gl.bindTexture(gl.TEXTURE_2D, t);
      for (const z of this.m.zonas) {
        const [a, n] = z.capas[c] || [0, 0], h = z.max[1];
        if (!n || z.min[0] - max(0, kx * h) - cx > medio + 3 || z.max[0] - min(0, kx * h) - cx < -medio - 3 || z.min[2] - max(0, kz * h) - cz > medio + 3 || z.max[2] - min(0, kz * h) - cz < -medio - 3) continue;
        gl.uniform4f(q.u('u_org'), z.ox - cx, 0, z.oz - cz, z.escala);
        gl.bindBuffer(gl.ARRAY_BUFFER, z.vb); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, z.ib); this.m.atributos(0);
        gl.drawElements(gl.TRIANGLES, n, gl.UNSIGNED_SHORT, a * 2);
      }
    }
  }

  faroles(cx, cz, medio) {
    const gl = this.m.gl, m = this.m, p = m.p.suelto, k = 1 / medio, hasta = medio * 1.42 + 12;
    gl.useProgram(p.id); gl.uniformMatrix4fv(p.u('u_vp'), false, new Float32Array([k, 0, 0, 0, 0, 0, 0, 0, 0, k, 0, 0, 0, 0, 0, 1])); gl.uniform1i(p.u('u_tex'), 0);
    gl.bindTexture(gl.TEXTURE_2D, m.atlas); gl.blendFunc(gl.SRC_ALPHA, gl.ONE); m.v = []; m.celda(94);
    for (const [fx, fz] of m.faroles) {
      const x = fx - cx, z = fz - cz, b = blanca(fx, fz);
      if (Math.hypot(x, z) > hasta) continue;
      m.piso(x, 0, z, 11.5, 11.5, 0, b ? [0.62, 0.76, 0.92, 0.60] : [1, 0.62, 0.27, 0.66]); m.piso(x, 0, z, 5.5, 5.5, 0, b ? [0.80, 0.90, 1, 0.50] : [1, 0.76, 0.42, 0.55]);
    }
    m.emitir();
  }

  junta(p, fbo, lado, m, paso) {
    const gl = this.m.gl, t = lado / N, x = (m.ix & (N - 1)) * t, y = (m.iz & (N - 1)) * t;
    gl.bindFramebuffer(gl.FRAMEBUFFER, fbo); gl.viewport(x, y, t, t); gl.enable(gl.SCISSOR_TEST); gl.scissor(x, y, t, t); gl.disable(gl.DEPTH_TEST); gl.depthMask(false);
    gl.useProgram(p.id); gl.uniform1i(p.u('u_tex'), 0); gl.uniform1f(p.u('u_px'), paso / this.crudo); gl.uniform2f(p.u('u_trozo'), MARGEN / this.crudo, (this.crudo - MARGEN * 2) / this.crudo);
    gl.bindTexture(gl.TEXTURE_2D, this.texCrudo); gl.bindBuffer(gl.ARRAY_BUFFER, this.m.cuadro); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
    gl.disableVertexAttribArray(1); gl.disableVertexAttribArray(2); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4); gl.enableVertexAttribArray(1); gl.enableVertexAttribArray(2);
    gl.disable(gl.SCISSOR_TEST); gl.depthMask(true);
  }
}
