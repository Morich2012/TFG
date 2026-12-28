package es.upm.tfg.app.ui;

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

/**
 * El circulito de «cargando» de arriba. Al cambiar de pestaña cada pantalla recarga en segundo plano
 * y casi siempre tarda menos de medio segundo: si el circulito salía y se iba cada vez, la pantalla
 * parecía dar un saltito. Ahora solo aparece si la carga tarda de verdad o si se ha pedido tirando
 * de la pantalla hacia abajo (en ese caso ya está girando y se deja).
 */
final class Refresco {

    static final long RETRASO_MS = 600;

    private Refresco() {
    }

    static void poner(SwipeRefreshLayout capa, boolean cargando) {
        Runnable pendiente = (Runnable) capa.getTag(es.upm.tfg.app.R.id.refresco_pendiente);
        if (pendiente != null) {
            capa.removeCallbacks(pendiente);
            capa.setTag(es.upm.tfg.app.R.id.refresco_pendiente, null);
        }
        if (!cargando) {
            capa.setRefreshing(false);
        } else if (!capa.isRefreshing()) {
            Runnable mostrar = () -> {
                capa.setTag(es.upm.tfg.app.R.id.refresco_pendiente, null);
                capa.setRefreshing(true);
            };
            capa.setTag(es.upm.tfg.app.R.id.refresco_pendiente, mostrar);
            capa.postDelayed(mostrar, RETRASO_MS);
        }
    }
}
