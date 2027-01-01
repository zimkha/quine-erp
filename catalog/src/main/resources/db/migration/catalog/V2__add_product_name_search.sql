-- Search ignores case and accents. One function for the stored names and for
-- the searched text; no extension. Changing it means dropping and re-adding
-- the column: stored values are not recomputed.
CREATE FUNCTION catalog.search_key(value text) RETURNS text
  LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
  RETURN translate(
    replace(replace(replace(
      lower(regexp_replace(normalize(value, NFD), '[\u0300-\u036f]', '', 'g')),
      'œ', 'oe'), 'æ', 'ae'), 'ß', 'ss'),
    U&'\00F8\0111\0142\00A0\202F\2007', 'odl   ');

ALTER TABLE catalog.products
  ADD COLUMN name_search text
  GENERATED ALWAYS AS (catalog.search_key(name)) STORED;
