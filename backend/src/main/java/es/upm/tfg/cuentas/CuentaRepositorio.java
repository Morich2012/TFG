package es.upm.tfg.cuentas;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

public interface CuentaRepositorio extends JpaRepository<Cuenta, Long> {

    List<Cuenta> findByFamiliaId(Long familiaId);

    /** Bloquea la fila hasta el final de la transacción (cerrar una hucha mientras se aporta). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Cuenta> findWithLockByIdAndFamiliaIdAndTipo(Long id, Long familiaId, TipoCuenta tipo);

    long countByTitularIdAndTipoAndCerradaEnIsNull(Long titularId, TipoCuenta tipo);
}
