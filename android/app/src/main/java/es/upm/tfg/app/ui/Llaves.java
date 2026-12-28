package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import es.upm.tfg.app.datos.Desbloqueos;
import es.upm.tfg.app.datos.Dto;

/**
 * El vídeo como llave de su mecánica: una pantalla de «Yo» (presupuesto, transferencias…) que ya se
 * ha desbloqueado por nivel no se abre hasta que el niño ve uno de sus vídeos y acierta la pregunta
 * (o lo ve, si no tiene pregunta). Así aprende el concepto antes de usarlo. Las pestañas de abajo
 * (tareas, tienda, huchas) no llevan llave: son lo básico de la app. Si la mecánica no tiene vídeos
 * a la vista, o los padres los han ocultado todos, se abre sin más.
 */
final class Llaves {

    /** Las mecánicas que abren una pantalla de «Yo» y por tanto pueden llevar llave. */
    static final List<String> CON_LLAVE = Arrays.asList("PRESUPUESTO", "TRANSFERENCIAS", "ADELANTO_PAGA",
            "SERVICIOS", "PRESTAMOS", "ESTADO_FAMILIAR");

    private Llaves() {
    }

    /** La pantalla que abre cada mecánica con llave, o null. */
    static Class<?> pantalla(String codigo) {
        if (codigo == null) {
            return null;
        }
        return switch (codigo) {
            case "PRESUPUESTO" -> PresupuestoActivity.class;
            case "TRANSFERENCIAS" -> TransferirActivity.class;
            case "ADELANTO_PAGA" -> AdelantoActivity.class;
            case "SERVICIOS" -> ServiciosActivity.class;
            case "PRESTAMOS" -> PrestamosActivity.class;
            case "ESTADO_FAMILIAR" -> BoteActivity.class;
            default -> null;
        };
    }

    /** El nombre de esa pantalla (el mismo texto que su botón en «Yo»), o 0. */
    static int nombre(String codigo) {
        if (codigo == null) {
            return 0;
        }
        return switch (codigo) {
            case "PRESUPUESTO" -> es.upm.tfg.app.R.string.titulo_presupuesto;
            case "TRANSFERENCIAS" -> es.upm.tfg.app.R.string.titulo_transferir;
            case "ADELANTO_PAGA" -> es.upm.tfg.app.R.string.titulo_adelanto;
            case "SERVICIOS" -> es.upm.tfg.app.R.string.titulo_servicios_hijo;
            case "PRESTAMOS" -> es.upm.tfg.app.R.string.titulo_prestamos;
            case "ESTADO_FAMILIAR" -> es.upm.tfg.app.R.string.titulo_bote;
            default -> 0;
        };
    }

    /** Si ya ha pasado el vídeo: acertada su pregunta o, si no tiene, visto. */
    static boolean superado(Dto.Video v) {
        return v.pregunta == null ? v.visto || v.acertado : v.acertado;
    }

    /**
     * El vídeo que tiene que ver para abrir {@code mecanica}, o null si ya puede (pasó alguno de sus
     * vídeos, no hay ninguno o aún no se sabe). Entre los que hay, el que le han recomendado y, si
     * no, el primero.
     */
    static Dto.Video llave(List<Dto.Video> videos, String mecanica) {
        if (videos == null || !CON_LLAVE.contains(mecanica)) {
            return null;
        }
        Dto.Video elegido = null;
        for (Dto.Video v : videos) {
            if (v.oculto || !mecanica.equals(v.mecanica)) {
                continue;
            }
            if (superado(v)) {
                return null;
            }
            if (elegido == null || (v.recomendado && !elegido.recomendado)
                    || (v.recomendado == elegido.recomendado && v.id < elegido.id)) {
                elegido = v;
            }
        }
        return elegido;
    }

    /**
     * Los vídeos pendientes, para el círculo naranja y la tarjeta de Inicio: la llave de cada pantalla
     * de «Yo» ya desbloqueada y los que le han recomendado sin pasar. Sin repetidos, las llaves primero.
     */
    static List<Dto.Video> pendientes(List<Dto.Video> videos, List<Dto.MecanicaMiembro> mecanicas) {
        Map<Long, Dto.Video> lista = new LinkedHashMap<>();
        if (videos == null) {
            return new ArrayList<>();
        }
        for (String codigo : CON_LLAVE) {
            Dto.MecanicaMiembro m = Desbloqueos.buscar(mecanicas, codigo);
            if (m != null && m.desbloqueada()) {
                Dto.Video v = llave(videos, codigo);
                if (v != null) {
                    lista.put(v.id, v);
                }
            }
        }
        for (Dto.Video v : videos) {
            if (v.recomendado && !v.oculto && !superado(v)) {
                lista.putIfAbsent(v.id, v);
            }
        }
        return new ArrayList<>(lista.values());
    }
}
