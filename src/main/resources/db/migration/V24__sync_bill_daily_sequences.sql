-- ROMS: V24 Migration - Normalize legacy BILL-YYYYMMDD-XXXX codes to B-YYYYMMDD-XXXX
-- and sync maximum daily sequences into daily_sequences

-- 1. Convert non-colliding legacy BILL-YYYYMMDD-XXXX codes directly to B-YYYYMMDD-XXXX
WITH candidates AS (
    SELECT id,
           'B-' || SUBSTRING(bill_code FROM 6 FOR 8) || '-' ||
           LPAD(
               CAST(SUBSTRING(bill_code FROM 15) AS BIGINT)::TEXT,
               GREATEST(4, LENGTH(CAST(SUBSTRING(bill_code FROM 15) AS BIGINT)::TEXT)),
               '0'
           ) AS target_code,
           ROW_NUMBER() OVER (
               PARTITION BY SUBSTRING(bill_code FROM 6 FOR 8), CAST(SUBSTRING(bill_code FROM 15) AS BIGINT)
               ORDER BY id
           ) AS dup_rank
    FROM bills
    WHERE bill_code ~ '^BILL-[0-9]{8}-[0-9]+$'
)
UPDATE bills b
SET bill_code = c.target_code
FROM candidates c
WHERE b.id = c.id
  AND c.dup_rank = 1
  AND NOT EXISTS (
      SELECT 1 FROM bills existing WHERE existing.bill_code = c.target_code
  );

-- 2. Resolve any colliding legacy BILL-YYYYMMDD-XXXX codes (when B-YYYYMMDD-XXXX already exists on the same date)
WITH max_b_per_day AS (
    SELECT SUBSTRING(bill_code FROM 3 FOR 8) AS date_str,
           MAX(CAST(SUBSTRING(bill_code FROM 12) AS BIGINT)) AS max_seq
    FROM bills
    WHERE bill_code ~ '^B-[0-9]{8}-[0-9]+$'
    GROUP BY SUBSTRING(bill_code FROM 3 FOR 8)
),
remaining_legacy AS (
    SELECT b.id,
           SUBSTRING(b.bill_code FROM 6 FOR 8) AS date_str,
           COALESCE(m.max_seq, 0) + ROW_NUMBER() OVER (
               PARTITION BY SUBSTRING(b.bill_code FROM 6 FOR 8)
               ORDER BY b.created_at ASC, b.id ASC
           ) AS new_seq
    FROM bills b
    LEFT JOIN max_b_per_day m ON m.date_str = SUBSTRING(b.bill_code FROM 6 FOR 8)
    WHERE b.bill_code ~ '^BILL-[0-9]{8}-[0-9]+$'
)
UPDATE bills b
SET bill_code = 'B-' || r.date_str || '-' ||
                LPAD(r.new_seq::TEXT, GREATEST(4, LENGTH(r.new_seq::TEXT)), '0')
FROM remaining_legacy r
WHERE b.id = r.id;

-- 3. Sync daily_sequences for BILL-YYYYMMDD with current maximum sequences
INSERT INTO daily_sequences (seq_key, last_value)
SELECT 'BILL-' || SUBSTRING(bill_code FROM 3 FOR 8) AS seq_key,
       MAX(CAST(SUBSTRING(bill_code FROM 12) AS BIGINT)) AS last_value
FROM bills
WHERE bill_code ~ '^B-[0-9]{8}-[0-9]+$'
GROUP BY SUBSTRING(bill_code FROM 3 FOR 8)
ON CONFLICT (seq_key) DO UPDATE
    SET last_value = GREATEST(daily_sequences.last_value, EXCLUDED.last_value);
