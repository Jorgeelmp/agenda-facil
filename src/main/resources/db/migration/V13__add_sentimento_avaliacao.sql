ALTER TABLE avaliacao ADD COLUMN sentimento VARCHAR(10);
ALTER TABLE avaliacao ADD CONSTRAINT ck_avaliacao_sentimento CHECK (sentimento IN ('POSITIVO', 'NEUTRO', 'NEGATIVO'));
