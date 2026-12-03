-- Script aditivo compatible con dbbvc sin modificar ni eliminar datos existentes
CREATE TABLE IF NOT EXISTS tnotification (
  idNotification CHAR(36) PRIMARY KEY,
  type VARCHAR(30) NOT NULL,
  severity VARCHAR(20) NOT NULL,
  title VARCHAR(120) NOT NULL,
  message VARCHAR(255) NOT NULL,
  isRead BOOLEAN NOT NULL DEFAULT FALSE,
  idLot CHAR(36) NULL,
  idProduct CHAR(36) NULL,
  referenceDate DATE NULL,
  createdAt DATETIME NOT NULL,
  readAt DATETIME NULL,
  FOREIGN KEY (idLot) REFERENCES tlot(idLot),
  FOREIGN KEY (idProduct) REFERENCES tproduct(idProduct)
);
