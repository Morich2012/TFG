# Trazabilidad: requisitos → pruebas

La matriz de `docs/analisis/requisitos.md` enlaza cada requisito con sus casos de uso, operaciones y
tablas, y dice que «al implementar se añadirá una columna con las pruebas». Esa columna está aquí, en un
archivo aparte, para no tocar el texto del análisis. Se puede copiar como columna nueva de la matriz o
como tabla del capítulo de pruebas.

Pruebas del backend en `backend/src/test/java/es/upm/tfg/` (integración con PostgreSQL real) y de la
app en `android/app/src/test/java/es/upm/tfg/app/`. Entre paréntesis, la prueba más representativa.
Estado a 21 dic 2026, con los PR #30-#38 abiertos (marcados).

## Requisitos funcionales

| RF | Requisito (resumido) | Pruebas |
|---|---|---|
| RF-01 | Registro del adulto y la familia | `AccesoTest` (`elRegistroCreaLaFamiliaYAlAdultoComoAdministrador`, `noSePuedeRegistrarDosVecesElMismoCorreo`, `elLoginCompruebaLaContrasena`) |
| RF-02 | Invitar a un segundo adulto | `AccesoTest` (`unSegundoAdultoSeUneConUnaInvitacion`, `unCodigoDeVinculacionNoSirveParaUnirseComoAdulto`) |
| RF-03 | Alta de un hijo sin correo | `FamiliaTest` (`elAltaDeUnHijoCreaSuMonederoYGuardaSoloElAnioDeNacimiento`, `elAltaDevuelveLaUbicacionDelNuevoMiembro`) |
| RF-04 | Entrada del hijo con PIN o QR | `AccesoTest` (`elMovilDelHijoSeVinculaConUnCodigoDeUnSoloUso`, `elPinSeCompruebaConLimiteDeIntentos`); app: `ClienteApiTest` (código de vinculación) |
| RF-05 | Editar o dar de baja a un miembro | `FamiliaTest` (`reglasAlEditarMiembros`, `laBajaAnonimizaAlMiembroYCierraSusSesiones`, `soloElAdministradorDaDeBajaYNadieLoDaDeBajaAEl`, `unAdultoRevocaElMovilPerdidoDeUnHijo`) |
| RF-06 | Crear tareas únicas o periódicas | `TareasTest` (`unaTareaSemanalSoloSaleLosDiasElegidos`, `unaTareaUnicaSeAsignaAlCrearlaYSigueAbiertaHastaSuFechaLimite`, `lasTareasMalDefinidasSeRechazan`, `editarUnaTareaNoCambiaLoYaPactado`, `archivarUnaTareaBorraSusPendientesYLaConserva`) |
| RF-07 | El hijo marca una tarea como hecha | `TareasTest` (`unHijoSoloVeYEntregaSusTareas`, `unaTareaDiariaNoEntregadaCaducaAlAcabarSuDia`) |
| RF-08 | Aprobar o rechazar; al aprobar se paga | `TareasTest` (`unaTareaAprobadaPagaLaRecompensaPactadaUnaSolaVez`, `unaAprobacionRepetidaConLaMismaClaveNoPagaDosVeces`, `unaTareaRechazadaVuelveAPendienteConElMotivo`) |
| RF-09 | Monedero con saldo calculado de los movimientos | `LibroContableTest` (`cadaMovimientoActualizaLosDosSaldosYLaFamiliaSumaCero`, `elSaldoSoloCambiaConUnMovimiento`); `CuentasTest` (`unHijoVeSoloSusCuentasYUnAdultoLasDeTodosSinElBanco`) |
| RF-10 | Movimientos inmutables con fecha, tipo, concepto y autor | `LibroContableTest` (`losMovimientosNoSePuedenModificarNiBorrar`, `cadaTipoDeMovimientoVaEnSuSentido`, `unaCorreccionAnulaElOriginalEnteroYUnaSolaVez`); `CuentasTest` (`elHistorialVaDelMasRecienteAlMasAntiguoConElSaldoTrasCadaMovimiento`) |
| RF-11 | Paga periódica con reparto al ahorro | `PagaTest` (`pagaCadaSemanaConSuParteALaHuchaYUnaSolaVez`, `recuperaLosAtrasadosHasta52YLosMensualesCaenEnSuDia`, `rechazaDatosQueNoEncajan`) |
| RF-12 | Ajustes manuales justificados | `CuentasTest` (`unAjusteIngresaORetiraYNuncaDejaElMonederoEnNegativo`, `unHijoNoPuedeHacerAjustes`, `unaCorreccionDevuelveElDineroUnaSolaVez`) |
| RF-13 | Transferir a un hermano | `TransferenciasTest` (`unHijoEnviaMonedasAUnHermano`, `soloAUnHermanoDeLaFamilia`); prueba de extremo a extremo (#37) |
| RF-14 | Publicar recompensas | `TiendaTest` (`lasPlantillasYElCatalogo`, `precioEnMonedasOEurosPeroExacto`) |
| RF-15 | Comprar con saldo; el adulto entrega | `TiendaTest` (`unaCompraCobraRestaExistenciasYEnsenaElCosteDeOportunidad`, `sinSaldoOConElPrecioCambiadoNoSeCompra`, `entregarOCancelarUnaCompra`, `laMismaIdempotencyKeyNoCompraDosVeces`); app: `CosteCompraTest` |
| RF-16 | Cada gasto con su categoría | `CuentasTest` (`lasCategoriasComunesLasVeTodaLaFamilia`); `CalculoEstadisticasTest`; app: `IconosTest` (#38) |
| RF-17 | Inflación mensual en la tienda | `InflacionTest` (`subeCadaMesSinPerderDecimalesYSoloUnaVez`, `desactivadaNoSube`) |
| RF-18 | Huchas con meta; mover dinero | `HuchasTest` (`unHijoCreaUnaHuchaYAhorraHastaLaMeta`, `retirarYCerrarDevuelvenElDineroAlMonedero`, `reglasDeLasHuchas`, `laMismaIdempotencyKeyNoAportaDosVeces`) |
| RF-19 | Interés liquidado periódicamente | `InteresesTest` (9 pruebas: redondeo, simple y compuesto, saldo mínimo, periodos atrasados); app: `FinanzasTest` (misma fórmula) |
| RF-20 | Bloquear una hucha a cambio de un extra | `HuchasTest` (`unaHuchaBloqueadaSoloSeVaciaRenunciandoAlPremio`, `elPremioPorEsperarSeFijaAlBloquearYSeCobraAlLlegarLaFecha`, `quienSacaSuDineroElMismoDiaDeLaFechaCobraElPremio`) |
| RF-21 | Presupuesto semanal con avisos | `PresupuestoTest` (`elHijoPlanificaVeLoGastadoYAlCerrarGanaExperiencia`, `gastarSinPartidaIncumpleYPlanificarDespuesDeGastarNoDaExperiencia`, `validaciones`); app: `PresupuestosTest` (`avisaAlLlegarAlOchentaYAlPasarse`) |
| RF-22 | Experiencia y nivel | `ExperienciaTest` (`lasTareasDanPocaExperienciaYSoloTresAlDia`, `ahorrarDaExperienciaUnaVezPorSemana`, `llenarUnaHuchaSoloCuentaSiLlevaUnaSemanaYSubeDeNivel`); `CurvaNivelesTest`; `EsquemaIteracion4Test` (`laExperienciaSeSumaUnaVezYNoSeModifica`) |
| RF-23 | Logros automáticos | `ExperienciaTest` (`diezSemanasSeguidasAhorrandoDanAhorradorConstante`, `cobrarInteresDaExperienciaYSusLogros`); `PresupuestoTest` (`cuatroSemanasSeguidasDanElLogroPlanificador`) |
| RF-24 | Retos semanales | `RetosTest` (`elHijoAceptaVaViendoSuProgresoYAlSuperarloCobra`, `fallarCaducarYRetirar`, `cadaTipoSeCompruebaConElLibro`); `EsquemaIteracion4Test`; app: `RetosTest` |
| RF-25 | Mecánicas que se desbloquean por nivel | `MecanicasTest` (`unHijoNuevoSoloTieneLoDeSuNivelYElRestoDiceCuandoSeAbre`, `sinLaMecanicaDeInteresElPeriodoSeCierraSinPagar`); `ContratoApiTest` (`cadaOperacionPideLaMecanicaDeSuEtiquetaXMecanica`); app: `DesbloqueosTest`, `NovedadesTest` |
| RF-26 | Gráficas de saldo, gasto y ahorro | `EstadisticasTest`, `CalculoEstadisticasTest` (`laSerieDaElSaldoAlFinalDeCadaPeriodo`, `unaDevolucionRestaDelGastoYUnaCorreccionAnulaElOriginal`) |
| RF-27 | Resumen de cada hijo para el adulto | `EstadisticasTest` (`resumeLoQueHaGanadoGastadoYAhorrado`); app: `ResumenesTest` (`sumaLasHuchasDeCadaHijoYSeparaElMonedero`) |
| RF-28 | Avisos en la app | App: `PresupuestosTest` (`avisaAlLlegarAlOchentaYAlPasarse`), `NovedadesTest` (`nuevaEtapaHuchaLlenaYRetoSuperado`, `subirDeNivelTraeLasMecanicasYLogrosNuevos`), `MomentosTest`; los avisos son dentro de la app, sin notificaciones del sistema (trabajo futuro) |
| RF-34 | Etapas por edad y nivel; los padres las ajustan | `ServicioEtapasTest` (`laEtapaDependeDeLaEdadYDelNivel`, `losPadresPuedenFijarLaEtapaYLosAdultosNoTienen`); `MecanicasTest` (`losPadresAdelantanYDesactivanMecanicasYVuelvenAAutomatica`, `alFijarLaEtapaSeAbreLoDeLasAnterioresYLoDeLaSuyaVaPorNivel`) |
| RF-35 | Tipo de cambio y precios en euros | `FamiliaTest` (`unAdultoCambiaElNombreDeLaMonedaYElTipoDeCambio`); `TiendaTest` (`precioEnMonedasOEurosPeroExacto`); app: `FinanzasTest` |
| RF-36 | Pago pendiente al canjear o comprar dinero real | `TiendaTest` (`canjearMonedasPorEurosYSaldarElPago`, `unaCompraEnDineroRealApuntaLoQueSeDebe`) |
| RF-37 | Plantillas de tareas y recompensas | `TareasTest` (`lasPlantillasSonSoloParaLosAdultos`); `TiendaTest` (`lasPlantillasYElCatalogo`) |
| RF-43 | Hitos: quién tiene cada logro | `ExperienciaTest` (`losHitosDicenQuienTieneCadaLogroYQuienFaltaSinPuntos`) |
| RF-44 | Cuestionario al empezar y después | `CuestionariosTest` (`elCuestionarioNoEnsenaLaRespuestaCorrecta`, `corrigePorAreaYSoloUnaVezPorMomento`, `rechazaRespuestasIncompletasOAjenas`); app: `CuestionariosTest` |
| — | Felicitaciones de los adultos (bloque 8.5b) | `FelicitacionesTest` (4 pruebas) |
| — | Borrar la familia entera (RGPD, #35) | `FamiliaTest.elAdministradorBorraLaFamiliaConTodosSusDatos` (#35); `LibroContableTest` (`unaFamiliaConMovimientosSePuedeBorrarEntera`); `TareasTest`, `TiendaTest` y `EsquemaIteracion4Test` (borrado con datos) |

## Requisitos no funcionales

| RNF | Requisito | Cómo se comprueba |
|---|---|---|
| RNF-01 | Autenticación JWT y hash robusto | `AccesoTest` (`sinTokenOConUnTokenFalsoLaApiResponde401`, `elTokenDeRefrescoSeRotaEnCadaUso`, `cerrarSesionRevocaElTokenDeRefresco`, límite de contraseña en #31); app: `ClienteApiTest` (renovación automática, sesión revocada) |
| RNF-02 | Autorización por rol | `AccesoTest` (`unHijoNoPuedeHacerOperacionesDeAdulto`) y una prueba de roles en casi cada clase (`unHijoNoPuedeHacerAjustes`, `soloLosAdultosConfiguranElInteresYTodosLoVen`...) |
| RNF-03 | Aislamiento entre familias | `FamiliaTest` (`laRutaDeOtraFamiliaRespondeNoEncontrado`, `unMiembroDeOtraFamiliaNoExiste`); `LibroContableTest` (`unaCuentaNoPuedeTenerUnTitularDeOtraFamilia`) |
| RNF-04 | HTTPS | Despliegue con Caddy (`despliegue/Caddyfile`); comprobación manual con el dominio real |
| RNF-05 | Del menor solo nombre, avatar y año | `FamiliaTest` (`elAltaDeUnHijoCreaSuMonederoYGuardaSoloElAnioDeNacimiento`) |
| RNF-06 | Consentimiento y borrado | `FamiliaTest` (`elAltaSinConsentimientoSeRechaza`, `laBajaAnonimizaAlMiembroYCierraSusSesiones`, borrado de familia en #35) |
| RNF-07 | Cantidades enteras | `InteresesTest` (`elCalculoRedondeaHaciaAbajo`); `InflacionTest` (`subeCadaMesSinPerderDecimalesYSoloUnaVez`); app: `FinanzasTest` |
| RNF-08 | Sin saldos negativos; transacciones | `LibroContableTest` (`unMonederoNoPuedeQuedarEnNegativo`); `CuentasTest` (`unaCorreccionNoPuedeDejarAlHijoEnNegativo`); `IdempotencyKey` en `CuentasTest`, `TareasTest`, `TiendaTest`, `HuchasTest` |
| RNF-09 | Historial de solo inserción | `LibroContableTest` (`losMovimientosNoSePuedenModificarNiBorrar`); `EsquemaIteracion4Test` (`laExperienciaSeSumaUnaVezYNoSeModifica`) |
| RNF-10 | Acciones del hijo en tres pasos como máximo | Revisión manual de cada pantalla en el móvil (bloque 8) |
| RNF-11 | SUS ≥ 68 | Evaluación con familias (`docs/evaluacion/`); `analisis_sus.py` con sus pruebas (#34) |
| RNF-12 | Respuesta < 1 s | `herramientas/medir_tiempos.py` en la CI (#37): P95 entre 4 y 13 ms en las 8 lecturas principales (21 dic, sin red). Falta repetirlo contra el servidor real durante el piloto |
| RNF-13 | Android 8.0 (API 26) | `minSdk = 26` y lint (`NewApi`) en cada PR |
| RNF-14 | Pruebas e integración continua | `.github/workflows/` (backend, android, demo #37, apk #32) |
| RNF-15 | Despliegue con Docker | Job `imagen` de `backend.yml` (#31): construye la imagen y valida `despliegue/compose.yaml` |

**Huecos que conviene decir en la memoria:** RNF-12 se ha medido con pocos datos y sin red (no es
una prueba de carga con muchas familias a la vez), y RNF-10 y RF-28 se comprueban a mano. No hay pruebas automáticas de la interfaz (Espresso).
