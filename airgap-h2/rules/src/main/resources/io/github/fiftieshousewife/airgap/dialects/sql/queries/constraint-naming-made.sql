SELECT tc.table_schema, tc.table_name, tc.constraint_name, tc.constraint_type,
tc.index_name, (SELECT LISTAGG(k.column_name, '_') WITHIN GROUP (ORDER BY k.ordinal_position)
FROM information_schema.key_column_usage k WHERE k.constraint_schema = tc.constraint_schema
  AND k.constraint_name = tc.constraint_name) FROM information_schema.table_constraints tc
WHERE LOWER(tc.table_name) = ? AND tc.constraint_type IN ('PRIMARY KEY', 'UNIQUE', 'FOREIGN KEY')
