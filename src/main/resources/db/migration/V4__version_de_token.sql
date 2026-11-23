-- Los tokens llevan la versión del usuario. Al cambiar la clave se incrementa
-- y los tokens anteriores dejan de servir (hallazgo H2 de la auditoría).
ALTER TABLE usuario
  ADD COLUMN token_version INT NOT NULL DEFAULT 0 AFTER debe_cambiar_clave;
