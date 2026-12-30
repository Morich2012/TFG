package es.upm.tfg.tienda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import es.upm.tfg.PruebaIntegracion;

/** Tienda por la API: catálogo, compras, entregas, cancelaciones, canjes y pagos (RF-14..16, RF-35..37). */
class TiendaTest extends PruebaIntegracion {

    @Autowired
    JdbcClient jdbc;

    private long categoria(String nombre) {
        return jdbc.sql("SELECT id FROM categoria WHERE familia_id IS NULL AND nombre = ?").param(nombre)
                .query(Long.class).single();
    }

    private long crearRecompensa(Sesion adulto, String cuerpo) throws Exception {
        String res = mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"), cuerpo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(res, "$.id");
    }

    private long helado(Sesion adulto, Integer existencias) throws Exception {
        return crearRecompensa(adulto, """
                {"nombre":"Helado","tipo":"REGALO","categoriaId":%d,"precio":20%s}"""
                .formatted(categoria("Chuches y caprichos"), existencias == null ? "" : ",\"existencias\":" + existencias));
    }

    private ResultActions comprar(Sesion hijo, long recompensa, Long precioEsperado, String clave) throws Exception {
        var peticion = json(post(fam(hijo) + "/compras"), "{\"recompensaId\":%d%s}".formatted(recompensa,
                precioEsperado == null ? "" : ",\"precioEsperado\":" + precioEsperado));
        if (clave != null) {
            peticion = peticion.header("Idempotency-Key", clave);
        }
        return mvc.perform(con(hijo, peticion));
    }

    private long saldoMonedero(long hijo) {
        return jdbc.sql("SELECT saldo FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO'").param(hijo)
                .query(Long.class).single();
    }

    @Test
    void lasPlantillasYElCatalogo() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        mvc.perform(con(adulto, get("/api/v1/plantillas-recompensa")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(16))) // 6 de V4 + 10 de V26
                // Cada plantilla dice su categoría; solo la de dinero real trae su importe en euros.
                .andExpect(jsonPath("$[?(@.nombre == 'Sobre de cromos')].categoriaId")
                        .value(contains((int) categoria("Juguetes y juegos"))))
                .andExpect(jsonPath("$[?(@.tipo == 'DINERO_REAL')].precioEuros").value(contains(5.0, 10.0)))
                .andExpect(jsonPath("$[?(@.tipo != 'DINERO_REAL' && @.precioEuros)]").isEmpty());
        mvc.perform(con(lucia, get("/api/v1/plantillas-recompensa"))).andExpect(status().isForbidden());

        // Con la plantilla del cine, en euros: 12 € con 10 monedas por euro son 120 monedas.
        long plantillaCine = jdbc.sql("SELECT id FROM plantilla_recompensa WHERE nombre = 'Ir al cine'")
                .query(Long.class).single();
        mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"), """
                {"nombre":"Cine el sábado","tipo":"ACTIVIDAD","categoriaId":%d,"precioEuros":12.00,"plantillaId":%d}"""
                .formatted(categoria("Ocio y actividades"), plantillaCine))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/recompensas/")))
                .andExpect(jsonPath("$.precio").value(120))
                .andExpect(jsonPath("$.precioEuros").value(12.0))
                .andExpect(jsonPath("$.icono").value("entrada"))
                .andExpect(jsonPath("$.categoria.nombre").value("Ocio y actividades"));
        helado(adulto, null);

        // El hijo ve el catálogo de la más barata a la más cara, pero no puede publicar.
        mvc.perform(con(lucia, get(fam(lucia) + "/recompensas")))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nombre").value("Helado"))
                .andExpect(jsonPath("$[1].nombre").value("Cine el sábado"));
        mvc.perform(con(lucia, json(post(fam(lucia) + "/recompensas"), """
                {"nombre":"Trampa","tipo":"REGALO","categoriaId":%d,"precio":1}""".formatted(categoria("Otros")))))
                .andExpect(status().isForbidden());
    }

    @Test
    void precioEnMonedasOEurosPeroExacto() throws Exception {
        Sesion adulto = registrarFamilia();
        long cat = categoria("Otros");
        // Ni los dos precios ni ninguno.
        mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"), """
                {"nombre":"X","tipo":"REGALO","categoriaId":%d,"precio":10,"precioEuros":1}""".formatted(cat))))
                .andExpect(status().isBadRequest());
        mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"), """
                {"nombre":"X","tipo":"REGALO","categoriaId":%d}""".formatted(cat))))
                .andExpect(status().isBadRequest());
        // 0,15 € con 10 monedas por euro serían 1,5 monedas.
        mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"), """
                {"nombre":"X","tipo":"REGALO","categoriaId":%d,"precioEuros":0.15}""".formatted(cat))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
        // Dinero real: con 3 monedas por euro, 10 monedas no son céntimos exactos.
        mvc.perform(con(adulto, json(patch(fam(adulto)), "{\"monedasPorEuro\":3}"))).andExpect(status().isOk());
        mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"), """
                {"nombre":"Dinero","tipo":"DINERO_REAL","categoriaId":%d,"precio":10}""".formatted(categoria("Dinero real")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("prueba con 9")));
        // Una categoría de otra familia no vale.
        mvc.perform(con(adulto, json(post(fam(adulto) + "/recompensas"), """
                {"nombre":"X","tipo":"REGALO","categoriaId":999999,"precio":5}""")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unaCompraCobraRestaExistenciasYEnsenaElCosteDeOportunidad() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        activarMecanica(adulto, hijo, "HUCHA_META");
        Sesion lucia = vincularHijo(adulto, hijo);
        long helado = helado(adulto, 2);
        ingresar(adulto, hijo, 70);
        // Una hucha a la que le faltan 50 monedas.
        mvc.perform(con(lucia, json(post(fam(lucia) + "/huchas"), "{\"nombre\":\"Bici nueva\",\"meta\":50}")))
                .andExpect(status().isCreated());

        comprar(lucia, helado, 20L, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PEDIDA"))
                .andExpect(jsonPath("$.nombreRecompensa").value("Helado"))
                .andExpect(jsonPath("$.precioPagado").value(20))
                .andExpect(jsonPath("$.saldoRestante").value(50))
                .andExpect(jsonPath("$.mensajeCosteOportunidad")
                        .value("Si hubieras ahorrado estas 20 bellotas, te faltarían 30 en vez de 50 para tu hucha «Bici nueva»"));
        assertThat(saldoMonedero(hijo)).isEqualTo(50);

        // El gasto queda en el libro con la categoría de la recompensa.
        String categoria = jdbc.sql("""
                SELECT c.nombre FROM movimiento m JOIN categoria c ON c.id = m.categoria_id
                 WHERE m.tipo = 'COMPRA' AND m.cuenta_origen_id = (SELECT id FROM cuenta WHERE titular_id = ? AND tipo = 'MONEDERO')""")
                .param(hijo).query(String.class).single();
        assertThat(categoria).isEqualTo("Chuches y caprichos");

        comprar(lucia, helado, null, null).andExpect(status().isCreated());
        comprar(lucia, helado, null, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("AGOTADA"));
        mvc.perform(con(adulto, get(fam(adulto) + "/recompensas")))
                .andExpect(jsonPath("$[0].existencias").value(0));

        // El adulto ve las dos compras por entregar en su resumen; el hijo las suyas.
        mvc.perform(con(adulto, get(fam(adulto) + "/resumen")))
                .andExpect(jsonPath("$.comprasPorEntregar").value(2))
                .andExpect(jsonPath("$.hijos[0].gastadoEstaSemana").value(40));
        mvc.perform(con(lucia, get(fam(lucia) + "/compras")))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].saldoRestante").doesNotExist());
    }

    @Test
    void sinSaldoOConElPrecioCambiadoNoSeCompra() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long helado = helado(adulto, null);
        ingresar(adulto, hijo, 15);
        comprar(lucia, helado, 20L, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"))
                .andExpect(jsonPath("$.detail").value("Faltan 5 bellotas"));

        ingresar(adulto, hijo, 20);
        mvc.perform(con(adulto, json(patch(fam(adulto) + "/recompensas/{id}", helado), "{\"precio\":25}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(25));
        comprar(lucia, helado, 20L, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PRECIO_CAMBIADO"));
        assertThat(saldoMonedero(hijo)).isEqualTo(35);

        mvc.perform(con(lucia, get(fam(lucia) + "/recompensas/{id}/precios", helado)))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].motivo").value("ALTA"))
                .andExpect(jsonPath("$[0].precio").value(20))
                .andExpect(jsonPath("$[1].motivo").value("EDICION"))
                .andExpect(jsonPath("$[1].precio").value(25));

        // Una recompensa archivada ya no se ve ni se puede comprar.
        mvc.perform(con(adulto, delete(fam(adulto) + "/recompensas/{id}", helado))).andExpect(status().isNoContent());
        mvc.perform(con(lucia, get(fam(lucia) + "/recompensas"))).andExpect(jsonPath("$", hasSize(0)));
        comprar(lucia, helado, null, null).andExpect(status().isConflict());
    }

    @Test
    void laMismaIdempotencyKeyNoCompraDosVeces() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long helado = helado(adulto, null);
        ingresar(adulto, hijo, 100);
        String primera = comprar(lucia, helado, null, "compra-1").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        comprar(lucia, helado, null, "compra-1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id(primera, "$.id")));
        assertThat(saldoMonedero(hijo)).isEqualTo(80);
    }

    @Test
    void entregarOCancelarUnaCompra() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long helado = helado(adulto, 1);
        ingresar(adulto, hijo, 50);
        long compra1 = id(comprar(lucia, helado, null, null).andReturn().getResponse().getContentAsString(), "$.id");

        // Un hijo no puede entregarse ni cancelarse compras.
        mvc.perform(con(lucia, put(fam(lucia) + "/compras/{id}/entrega", compra1))).andExpect(status().isForbidden());

        // Cancelar devuelve las monedas y la existencia.
        mvc.perform(con(adulto, put(fam(adulto) + "/compras/{id}/cancelacion", compra1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADA"))
                .andExpect(jsonPath("$.resueltaEn").isString());
        assertThat(saldoMonedero(hijo)).isEqualTo(50);
        mvc.perform(con(adulto, put(fam(adulto) + "/compras/{id}/cancelacion", compra1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("ESTADO_INVALIDO"));
        mvc.perform(con(adulto, get(fam(adulto) + "/resumen")))
                .andExpect(jsonPath("$.hijos[0].gastadoEstaSemana").value(0));

        long compra2 = id(comprar(lucia, helado, null, null).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(adulto, put(fam(adulto) + "/compras/{id}/entrega", compra2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ENTREGADA"));
        mvc.perform(con(adulto, put(fam(adulto) + "/compras/{id}/cancelacion", compra2)))
                .andExpect(status().isConflict());
        mvc.perform(con(adulto, get(fam(adulto) + "/compras").param("estado", "ENTREGADA")))
                .andExpect(jsonPath("$", hasSize(1)));
        assertThat(saldoMonedero(hijo)).isEqualTo(30);
    }

    @Test
    void canjearMonedasPorEurosYSaldarElPago() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        ingresar(adulto, hijo, 80);

        // Con 10 monedas por euro, 50 monedas son 5,00 €.
        String pago = mvc.perform(con(lucia, json(post(fam(lucia) + "/canjes"), "{\"cantidad\":50}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importeCentimos").value(500))
                .andExpect(jsonPath("$.origen").value("CANJE"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andReturn().getResponse().getContentAsString();
        assertThat(saldoMonedero(hijo)).isEqualTo(30);
        mvc.perform(con(adulto, get(fam(adulto) + "/resumen"))).andExpect(jsonPath("$.totalDebidoCentimos").value(500));
        mvc.perform(con(lucia, get(fam(lucia) + "/pagos-pendientes"))).andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(con(lucia, put(fam(lucia) + "/pagos-pendientes/{id}/pago", id(pago, "$.id"))))
                .andExpect(status().isForbidden());
        mvc.perform(con(adulto, put(fam(adulto) + "/pagos-pendientes/{id}/pago", id(pago, "$.id"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PAGADO"))
                .andExpect(jsonPath("$.pagadoEn").isString());
        mvc.perform(con(adulto, put(fam(adulto) + "/pagos-pendientes/{id}/pago", id(pago, "$.id"))))
                .andExpect(status().isConflict());
        mvc.perform(con(adulto, get(fam(adulto) + "/pagos-pendientes"))).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(con(adulto, get(fam(adulto) + "/pagos-pendientes").param("estado", "PAGADO")))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(con(adulto, get(fam(adulto) + "/resumen"))).andExpect(jsonPath("$.totalDebidoCentimos").value(0));

        // Con 3 monedas por euro, 10 monedas no dan céntimos exactos: se propone 9.
        mvc.perform(con(adulto, json(patch(fam(adulto)), "{\"monedasPorEuro\":3}"))).andExpect(status().isOk());
        mvc.perform(con(lucia, json(post(fam(lucia) + "/canjes"), "{\"cantidad\":10}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("prueba con 9")));
    }

    @Test
    void unaCompraEnDineroRealApuntaLoQueSeDebe() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long cinco = crearRecompensa(adulto, """
                {"nombre":"5 € en mano","tipo":"DINERO_REAL","categoriaId":%d,"precio":50}"""
                .formatted(categoria("Dinero real")));
        ingresar(adulto, hijo, 100);
        String compra = comprar(lucia, cinco, null, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.pagoPendienteId").isNumber())
                .andReturn().getResponse().getContentAsString();
        mvc.perform(con(adulto, get(fam(adulto) + "/pagos-pendientes")))
                .andExpect(jsonPath("$[0].origen").value("COMPRA"))
                .andExpect(jsonPath("$[0].importeCentimos").value(500));

        // Pagar en mano entrega la compra.
        mvc.perform(con(adulto, put(fam(adulto) + "/pagos-pendientes/{id}/pago", id(compra, "$.pagoPendienteId"))))
                .andExpect(status().isOk());
        mvc.perform(con(lucia, get(fam(lucia) + "/compras")))
                .andExpect(jsonPath("$[0].estado").value("ENTREGADA"));

        // Cancelar una compra en dinero real aún no pagada borra la deuda.
        long otra = id(comprar(lucia, cinco, null, null).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(adulto, put(fam(adulto) + "/compras/{id}/cancelacion", otra))).andExpect(status().isOk());
        mvc.perform(con(adulto, get(fam(adulto) + "/resumen"))).andExpect(jsonPath("$.totalDebidoCentimos").value(0));
    }

    @Test
    void unaFamiliaConComprasSePuedeBorrarEntera() throws Exception {
        Sesion adulto = registrarFamilia();
        long hijo = altaHijo(adulto, "Lucía", 2016, null);
        Sesion lucia = vincularHijo(adulto, hijo);
        long cinco = crearRecompensa(adulto, """
                {"nombre":"5 € en mano","tipo":"DINERO_REAL","categoriaId":%d,"precio":50}"""
                .formatted(categoria("Dinero real")));
        ingresar(adulto, hijo, 200);
        long compra = id(comprar(lucia, cinco, null, null).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(con(adulto, put(fam(adulto) + "/compras/{id}/entrega", compra))).andExpect(status().isOk());
        comprar(lucia, cinco, null, null).andExpect(status().isCreated());
        mvc.perform(con(lucia, json(post(fam(lucia) + "/canjes"), "{\"cantidad\":20}"))).andExpect(status().isCreated());

        jdbc.sql("SELECT borrar_familia(?)").param(adulto.familiaId()).query().singleRow();
        long quedan = jdbc.sql("SELECT count(*) FROM compra WHERE familia_id = ?").param(adulto.familiaId())
                .query(Long.class).single();
        assertThat(quedan).isZero();
    }
}
