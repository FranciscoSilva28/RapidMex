// Seguimiento del pedido: consulta cada 4 s el estado (MongoDB) y la posición (ms-tracking, Cassandra)
(function () {
    const cfg = window.RMX_PEDIDO;
    const aviso = document.getElementById('tracking-aviso');
    const divMapa = document.getElementById('mapa');
    const textoPos = document.getElementById('posicion');
    const lista = document.getElementById('estados');
    const etiquetaEstado = document.getElementById('estado');
    const nombres = {creado: 'Creado', aceptado: 'Aceptado', en_preparacion: 'En preparación',
        en_camino: 'En camino', entregado: 'Entregado', cancelado: 'Cancelado', fallido: 'Fallido'};
    let mapa = null, marcador = null, linea = null, temporizador = null;

    function hora(iso) {
        return new Date(iso).toLocaleTimeString('es-MX', {hour: '2-digit', minute: '2-digit', second: '2-digit'});
    }

    function dibujar(pos, recorrido) {
        if (typeof L === 'undefined') { return; }
        divMapa.hidden = false;
        if (!mapa) {
            mapa = L.map(divMapa).setView([pos.latitud, pos.longitud], 15);
            L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',
                {maxZoom: 19, attribution: '© OpenStreetMap'}).addTo(mapa);
            if (cfg.destino) { L.circleMarker(cfg.destino, {radius: 8, color: '#C55A11'}).addTo(mapa).bindPopup('Destino'); }
            marcador = L.marker([pos.latitud, pos.longitud]).addTo(mapa).bindPopup('Repartidor');
            linea = L.polyline([], {color: '#C55A11', weight: 4, opacity: .7}).addTo(mapa);
            const puntos = (recorrido && recorrido.length ? recorrido : [[pos.latitud, pos.longitud]]).slice();
            if (cfg.destino) { puntos.push(cfg.destino); }
            mapa.fitBounds(L.latLngBounds(puntos).pad(0.2), {maxZoom: 16});
        } else {
            marcador.setLatLng([pos.latitud, pos.longitud]);
        }
        if (recorrido && recorrido.length) { linea.setLatLngs(recorrido); }
    }

    async function consultar() {
        try {
            const r = await fetch(cfg.url, {headers: {'Accept': 'application/json'}});
            if (!r.ok) { throw new Error(r.status); }
            const d = await r.json();
            etiquetaEstado.textContent = nombres[d.estado] || d.estado;
            etiquetaEstado.className = 'estado ' + d.estado;
            if (!d.tracking_disponible) {
                aviso.textContent = 'El seguimiento no está disponible por ahora; tu pedido sigue en curso.';
            } else if (!d.posicion) {
                aviso.textContent = 'Esperando la primera posición del repartidor…';
            } else {
                aviso.textContent = '';
                dibujar(d.posicion, d.recorrido);
                textoPos.textContent = 'Última posición: ' + d.posicion.latitud.toFixed(5) + ', '
                    + d.posicion.longitud.toFixed(5) + ' a las ' + hora(d.posicion.instante);
            }
            lista.innerHTML = '';
            (d.estados || []).forEach(function (e) {
                const li = document.createElement('li');
                li.textContent = (nombres[e.estado] || e.estado) + ' · ' + hora(e.instante);
                lista.appendChild(li);
            });
            if (d.estado === 'entregado' || d.estado === 'cancelado' || d.estado === 'fallido') {
                clearInterval(temporizador);
                if (d.estado === 'entregado') { aviso.textContent = 'Pedido entregado.'; }
            }
        } catch (e) {
            aviso.textContent = 'No se pudo consultar el seguimiento.';
        }
    }

    consultar();
    temporizador = setInterval(consultar, 4000);
})();
