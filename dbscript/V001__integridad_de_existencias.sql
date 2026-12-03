-- Aplicar una vez mediante psql con ON_ERROR_STOP, tras comprobar el respaldo.
-- Las restricciones preservan registros históricos y protegen escrituras nuevas.
-- Los datos heredados deben revisarse antes de ejecutar VALIDATE CONSTRAINT.
BEGIN;

ALTER TABLE tlot
    ADD CONSTRAINT uq_tlot_lote_producto UNIQUE (idLot, idProduct),
    ADD CONSTRAINT chk_tlot_stock_no_negativo CHECK (currentStock >= 0) NOT VALID;

ALTER TABLE tinventorymovementdetail
    ADD CONSTRAINT fk_movdetail_lote_producto
        FOREIGN KEY (idLot, idProduct) REFERENCES tlot (idLot, idProduct) NOT VALID,
    ADD CONSTRAINT chk_movdetail_cantidad_positiva CHECK (quantity > 0) NOT VALID;

ALTER TABLE tsaledetail
    ADD CONSTRAINT fk_saledetail_lote_producto
        FOREIGN KEY (idLot, idProduct) REFERENCES tlot (idLot, idProduct) NOT VALID,
    ADD CONSTRAINT chk_saledetail_cantidad_positiva CHECK (quantity > 0) NOT VALID;

CREATE INDEX idx_movdetail_lote_producto ON tinventorymovementdetail (idLot, idProduct);
CREATE INDEX idx_saledetail_lote_producto ON tsaledetail (idLot, idProduct);

COMMIT;
