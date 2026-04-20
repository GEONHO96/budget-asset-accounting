package com.arca.voucher.repository;

import com.arca.voucher.domain.Voucher;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.domain.VoucherStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {

    List<Voucher> findByPeriodIdOrderByVoucherDateDesc(Long periodId);

    List<Voucher> findByPeriodIdAndStatusOrderByVoucherDateDesc(Long periodId, VoucherStatus status);

    List<Voucher> findBySourceTypeAndSourceId(VoucherSourceType sourceType, Long sourceId);
}
