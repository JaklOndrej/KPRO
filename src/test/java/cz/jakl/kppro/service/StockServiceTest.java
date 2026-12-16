package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.persistence.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static cz.jakl.kppro.service.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {

    @Mock StockLevelRepository stockLevels;
    @Mock StockMovementRepository movements;
    @Mock WarehouseRepository warehouses;
    @Mock ProductRepository products;
    @Mock StockTransferRepository transfers;
    @Mock StockCountRepository counts;

    StockService service;

    Warehouse hk = warehouse(1, "HK", 1);
    Warehouse trb = warehouse(2, "TRB", 2);
    Product kaca = product(10, "KAC-CER", "129.00");

    @BeforeEach
    void setUp() {
        service = new StockService(stockLevels, movements, warehouses, products, transfers, counts, CLOCK);
        lenient().when(warehouses.findById(1L)).thenReturn(Optional.of(hk));
        lenient().when(warehouses.findById(2L)).thenReturn(Optional.of(trb));
        lenient().when(products.findById(10L)).thenReturn(Optional.of(kaca));
        lenient().when(products.lockForShare(10L)).thenReturn(Optional.of(kaca));
        lenient().when(transfers.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(counts.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void transferMovesStockWithPairOfMovements() {
        StockLevel trbLevel = level(kaca, trb, 10, 0);
        StockLevel hkLevel = level(kaca, hk, 1, 0);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel, trbLevel));

        service.transfer(2, 1, List.of(new StockService.TransferLine(10, 4)), "do Hradce");

        assertThat(trbLevel.getOnHand()).isEqualTo(6);
        assertThat(hkLevel.getOnHand()).isEqualTo(5);
        ArgumentCaptor<StockMovement> captor = ArgumentCaptor.forClass(StockMovement.class);
        verify(movements, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(StockMovement::getType, StockMovement::getQuantity)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(MovementType.TRANSFER_OUT, -4),
                        org.assertj.core.groups.Tuple.tuple(MovementType.TRANSFER_IN, 4));
        assertThat(captor.getAllValues().get(0).getTransfer()).isSameAs(captor.getAllValues().get(1).getTransfer());
    }

    @Test
    void transferCannotTakeReservedGoods() {
        StockLevel trbLevel = level(kaca, trb, 10, 8);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(level(kaca, hk, 0, 0), trbLevel));

        assertThatThrownBy(() -> service.transfer(2, 1, List.of(new StockService.TransferLine(10, 3)), null))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(trbLevel.getOnHand()).isEqualTo(10);
        verifyNoInteractions(movements);
    }

    @Test
    void stockCountWritesAdjustmentForDifference() {
        StockLevel trbLevel = level(kaca, trb, 20, 0);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(level(kaca, hk, 0, 0), trbLevel));

        StockCount count = service.count(2, Map.of(10L, 17), Map.of(10L, 20), "roční inventura garáže");

        assertThat(trbLevel.getOnHand()).isEqualTo(17);
        assertThat(count.getLines()).singleElement().satisfies(l -> {
            assertThat(l.getExpected()).isEqualTo(20);
            assertThat(l.getCounted()).isEqualTo(17);
        });
        ArgumentCaptor<StockMovement> captor = ArgumentCaptor.forClass(StockMovement.class);
        verify(movements).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(MovementType.ADJUSTMENT);
        assertThat(captor.getValue().getQuantity()).isEqualTo(-3);   // „proč 17 a ne 20“ (R3)
        assertThat(captor.getValue().getReason()).contains("roční inventura");
    }

    @Test
    void stockCountCannotGoBelowReserved() {
        StockLevel trbLevel = level(kaca, trb, 20, 5);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(level(kaca, hk, 0, 0), trbLevel));

        assertThatThrownBy(() -> service.count(2, Map.of(10L, 4), Map.of(), "inventura"))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(movements);
    }

    @Test
    void receiptIncreasesStock() {
        StockLevel hkLevel = level(kaca, hk, 2, 0);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel, level(kaca, trb, 0, 0)));

        service.receive(10, 1, 5, "dodávka");

        assertThat(hkLevel.getOnHand()).isEqualTo(7);
        verify(movements).save(any(StockMovement.class));
    }

    @Test
    void transferWithinSameWarehouseIsRejectedBeforeTouchingDatabase() {
        assertThatThrownBy(() -> service.transfer(1, 1, List.of(new StockService.TransferLine(10, 1)), null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("různé");
        verifyNoInteractions(transfers, movements, stockLevels);
    }

    @Test
    void transferOfInactiveProductIsRejected() {
        kaca.deactivate();

        assertThatThrownBy(() -> service.transfer(2, 1, List.of(new StockService.TransferLine(10, 1)), null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("neaktivní");
        verifyNoInteractions(movements);
    }

    @Test
    void stockCountRejectsNegativeQuantity() {
        assertThatThrownBy(() -> service.count(1, Map.of(10L, -1), Map.of(), "inventura"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("záporné");
        verifyNoInteractions(counts, movements);
    }

    @Test
    void stockCountRequiresNote() {
        assertThatThrownBy(() -> service.count(1, Map.of(10L, 3), Map.of(), " "))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(counts, movements);
    }

    @Test
    void receiptOfZeroIsRejected() {
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(level(kaca, hk, 0, 0), level(kaca, trb, 0, 0)));

        assertThatThrownBy(() -> service.receive(10, 1, 0, null)).isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(movements);
    }

    /** Mezi zobrazením formuláře a uložením se 3 ks expedovaly — korekce by je „vrátila“ na sklad. */
    @Test
    void stockCountIsRejectedWhenStockChangedMeanwhile() {
        StockLevel hkLevel = level(kaca, hk, 17, 0);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel, level(kaca, trb, 0, 0)));

        assertThatThrownBy(() -> service.count(1, Map.of(10L, 20), Map.of(10L, 20), "inventura"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("z 20 na 17");
        assertThat(hkLevel.getOnHand()).isEqualTo(17);
        verifyNoInteractions(movements);
    }

    @Test
    void receiptOverLimitIsRejectedInsteadOfOverflow() {
        StockLevel hkLevel = level(kaca, hk, 5, 0);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel, level(kaca, trb, 0, 0)));

        assertThatThrownBy(() -> service.receive(10, 1, Integer.MAX_VALUE, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("nesmí přesáhnout");
        assertThat(hkLevel.getOnHand()).isEqualTo(5);
        verifyNoInteractions(movements);
    }

    /** Uživatel musí vidět všechny změněné produkty naráz, ne jen první. */
    @Test
    void stockCountReportsEveryProductChangedMeanwhile() {
        Product vlacek = product(20, "VLACEK", "399.00");
        when(stockLevels.lockByProductIds(anyCollection()))
                .thenReturn(List.of(level(kaca, hk, 17, 0), level(vlacek, hk, 4, 0)));

        assertThatThrownBy(() -> service.count(1, Map.of(10L, 20, 20L, 5), Map.of(10L, 20, 20L, 5), "inventura"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("KAC-CER (z 20 na 17 ks)")
                .hasMessageContaining("VLACEK (z 5 na 4 ks)");
        verifyNoInteractions(movements);
    }
}
