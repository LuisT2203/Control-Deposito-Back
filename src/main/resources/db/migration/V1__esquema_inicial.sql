-- Esquema inicial del deposito de limpieza del colegio.
-- Once tablas. El kardex, el saldo, las alertas, los dias y el consolidado no se guardan: se calculan.
-- El esquema de autenticacion conserva la forma heredada de la tienda (id_usu, usuario, clave,
-- estado, id_rol, nombre_rol) y le agrega las columnas de auditoria.

CREATE TABLE rol (
  id_rol      INT AUTO_INCREMENT PRIMARY KEY,
  nombre_rol  VARCHAR(50) NOT NULL UNIQUE,
  descripcion VARCHAR(120) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE usuario (
  id_usu             INT AUTO_INCREMENT PRIMARY KEY,
  usuario            VARCHAR(100) NOT NULL UNIQUE,
  clave              VARCHAR(255) NOT NULL,
  estado             BOOLEAN NOT NULL DEFAULT TRUE,
  id_rol             INT NOT NULL,
  debe_cambiar_clave BOOLEAN NOT NULL DEFAULT TRUE,
  creado_en          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  creado_por         INT NULL,
  actualizado_en     DATETIME NULL,
  actualizado_por    INT NULL,
  CONSTRAINT fk_usuario_rol FOREIGN KEY (id_rol) REFERENCES rol (id_rol),
  CONSTRAINT fk_usuario_creador FOREIGN KEY (creado_por) REFERENCES usuario (id_usu),
  CONSTRAINT fk_usuario_editor FOREIGN KEY (actualizado_por) REFERENCES usuario (id_usu)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE persona (
  id_persona      INT AUTO_INCREMENT PRIMARY KEY,
  nombre          VARCHAR(80) NOT NULL,
  activo          BOOLEAN NOT NULL DEFAULT TRUE,
  actualizado_en  DATETIME NULL,
  actualizado_por INT NULL,
  CONSTRAINT uq_persona_nombre UNIQUE (nombre),
  CONSTRAINT fk_persona_editor FOREIGN KEY (actualizado_por) REFERENCES usuario (id_usu)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE area (
  id_area         INT AUTO_INCREMENT PRIMARY KEY,
  nombre          VARCHAR(80) NOT NULL UNIQUE,
  tipo            VARCHAR(20) NOT NULL,
  numero          VARCHAR(10) NULL UNIQUE,
  id_persona      INT NOT NULL,
  activo          BOOLEAN NOT NULL DEFAULT TRUE,
  actualizado_en  DATETIME NULL,
  actualizado_por INT NULL,
  CONSTRAINT ck_area_tipo CHECK (tipo IN ('BANO', 'COCINA', 'ENFERMERIA', 'COSMETOLOGIA', 'OTRO')),
  CONSTRAINT fk_area_persona FOREIGN KEY (id_persona) REFERENCES persona (id_persona),
  CONSTRAINT fk_area_editor FOREIGN KEY (actualizado_por) REFERENCES usuario (id_usu)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE producto (
  id_producto          INT AUTO_INCREMENT PRIMARY KEY,
  nombre               VARCHAR(100) NOT NULL UNIQUE,
  unidad               VARCHAR(20) NOT NULL,
  stock_minimo         DECIMAL(12,2) NOT NULL DEFAULT 0,
  controla_vencimiento BOOLEAN NOT NULL DEFAULT FALSE,
  una_por_area         BOOLEAN NOT NULL DEFAULT FALSE,
  activo               BOOLEAN NOT NULL DEFAULT TRUE,
  actualizado_en       DATETIME NULL,
  actualizado_por      INT NULL,
  CONSTRAINT fk_producto_editor FOREIGN KEY (actualizado_por) REFERENCES usuario (id_usu)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE area_producto (
  id_area_producto INT AUTO_INCREMENT PRIMARY KEY,
  id_area          INT NOT NULL,
  id_producto      INT NOT NULL,
  CONSTRAINT uq_area_producto UNIQUE (id_area, id_producto),
  CONSTRAINT fk_ap_area FOREIGN KEY (id_area) REFERENCES area (id_area),
  CONSTRAINT fk_ap_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ingreso (
  id_ingreso  INT AUTO_INCREMENT PRIMARY KEY,
  fecha       DATE NOT NULL,
  id_usuario  INT NOT NULL,
  observacion VARCHAR(255) NULL,
  creado_en   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_ingreso_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usu)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE lote (
  id_lote           INT AUTO_INCREMENT PRIMARY KEY,
  id_producto       INT NOT NULL,
  id_ingreso        INT NOT NULL,
  costo_unitario    DECIMAL(12,2) NOT NULL,
  fecha_vencimiento DATE NULL,
  cantidad_inicial  DECIMAL(12,2) NOT NULL,
  CONSTRAINT fk_lote_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto),
  CONSTRAINT fk_lote_ingreso FOREIGN KEY (id_ingreso) REFERENCES ingreso (id_ingreso),
  INDEX ix_lote_vencimiento (fecha_vencimiento)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE entrega (
  id_entrega  INT AUTO_INCREMENT PRIMARY KEY,
  tipo        VARCHAR(10) NOT NULL,
  fecha       DATE NOT NULL,
  id_persona  INT NOT NULL,
  id_usuario  INT NOT NULL,
  observacion VARCHAR(255) NULL,
  creado_en   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT ck_entrega_tipo CHECK (tipo IN ('AREA', 'PERSONAL')),
  CONSTRAINT fk_entrega_persona FOREIGN KEY (id_persona) REFERENCES persona (id_persona),
  CONSTRAINT fk_entrega_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usu),
  INDEX ix_entrega_fecha (fecha),
  INDEX ix_entrega_persona_fecha (id_persona, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE movimiento (
  id_movimiento        INT AUTO_INCREMENT PRIMARY KEY,
  tipo                 VARCHAR(20) NOT NULL,
  motivo               VARCHAR(20) NULL,
  fecha                DATE NOT NULL,
  id_producto          INT NOT NULL,
  id_lote              INT NULL,
  cantidad             DECIMAL(12,2) NOT NULL,
  costo_unitario       DECIMAL(12,2) NULL,
  id_entrega           INT NULL,
  id_area              INT NULL,
  id_usuario           INT NOT NULL,
  id_movimiento_origen INT NULL,
  observacion          VARCHAR(255) NULL,
  creado_en            DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT ck_movimiento_tipo CHECK (tipo IN ('INGRESO', 'ENTREGA', 'DEVOLUCION', 'BAJA', 'AJUSTE_MAS', 'AJUSTE_MENOS')),
  CONSTRAINT ck_movimiento_motivo CHECK (motivo IS NULL OR motivo IN ('VENCIMIENTO', 'DANO', 'COSTAL_TERMINADO', 'OTRO')),
  CONSTRAINT ck_movimiento_cantidad CHECK (cantidad > 0),
  CONSTRAINT fk_mov_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto),
  CONSTRAINT fk_mov_lote FOREIGN KEY (id_lote) REFERENCES lote (id_lote),
  CONSTRAINT fk_mov_entrega FOREIGN KEY (id_entrega) REFERENCES entrega (id_entrega),
  CONSTRAINT fk_mov_area FOREIGN KEY (id_area) REFERENCES area (id_area),
  CONSTRAINT fk_mov_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usu),
  CONSTRAINT fk_mov_origen FOREIGN KEY (id_movimiento_origen) REFERENCES movimiento (id_movimiento),
  INDEX ix_mov_producto_fecha (id_producto, fecha),
  INDEX ix_mov_lote (id_lote),
  INDEX ix_mov_area (id_area)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE periodo_area (
  id_periodo        INT AUTO_INCREMENT PRIMARY KEY,
  id_area           INT NOT NULL,
  id_producto       INT NOT NULL,
  fecha_inicio      DATE NOT NULL,
  fecha_fin         DATE NULL,
  motivo_cierre     VARCHAR(255) NULL,
  id_usuario_cierre INT NULL,
  abierto           TINYINT GENERATED ALWAYS AS (IF(fecha_fin IS NULL, 1, NULL)) STORED,
  actualizado_en    DATETIME NULL,
  actualizado_por   INT NULL,
  CONSTRAINT fk_periodo_area FOREIGN KEY (id_area) REFERENCES area (id_area),
  CONSTRAINT fk_periodo_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto),
  CONSTRAINT fk_periodo_cierre FOREIGN KEY (id_usuario_cierre) REFERENCES usuario (id_usu),
  CONSTRAINT fk_periodo_editor FOREIGN KEY (actualizado_por) REFERENCES usuario (id_usu),
  CONSTRAINT ck_periodo_fechas CHECK (fecha_fin IS NULL OR fecha_fin >= fecha_inicio),
  CONSTRAINT uq_periodo_abierto UNIQUE (id_area, id_producto, abierto),
  INDEX ix_periodo_area (id_area, id_producto, fecha_inicio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
