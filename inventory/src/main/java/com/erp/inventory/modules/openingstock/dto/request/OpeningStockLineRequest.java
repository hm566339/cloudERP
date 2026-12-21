package com.erp.inventory.modules.openingstock.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;
import java.util.UUID;

@Data
public class OpeningStockLineRequest {
    @NotNull(message = "warehouseLocationId is required")
    private UUID warehouseLocationId;
    @NotNull(message = "productId is required")
    private UUID productId;
    private UUID batchId;
    private UUID serialId;
    @NotNull(message = "quantity is required")
    @DecimalMin(value = "0.0001", inclusive = true, message = "quantity must be greater than zero")
    private BigDecimal quantity;
    @NotNull(message = "unitCost is required")
    @DecimalMin(value = "0.0", inclusive = true, message = "unitCost cannot be negative")
    private BigDecimal unitCost;
    private BigDecimal totalValue;
    @NotNull(message = "uomId is required")
    private UUID uomId;
}
