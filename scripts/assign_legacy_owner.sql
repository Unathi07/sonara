-- Offline operator action after a backup, with the app stopped.
-- psql ... -v owner_email='existing-account@example.com' -f scripts/assign_legacy_owner.sql
\set ON_ERROR_STOP on
\if :{?owner_email}
\else
  \echo 'Supply the email of the existing account that should own the legacy library.'
  \quit 1
\endif
BEGIN;
CREATE TEMP TABLE chosen_legacy_owner ON COMMIT DROP AS
    SELECT id FROM app_user WHERE email = lower(btrim(:'owner_email'));
DO $$ BEGIN
    IF (SELECT count(*) FROM chosen_legacy_owner) <> 1 THEN
        RAISE EXCEPTION 'Choose exactly one existing account; no ownership changes made';
    END IF;
END $$;
UPDATE song SET owner_id = (SELECT id FROM chosen_legacy_owner) WHERE owner_id IS NULL;
UPDATE playlist SET owner_id = (SELECT id FROM chosen_legacy_owner) WHERE owner_id IS NULL;
UPDATE playlist_song ps SET owner_id = (SELECT id FROM chosen_legacy_owner)
    WHERE ps.owner_id IS NULL
      AND EXISTS (SELECT 1 FROM playlist p WHERE p.id = ps.playlist_id AND p.owner_id = (SELECT id FROM chosen_legacy_owner))
      AND EXISTS (SELECT 1 FROM song s WHERE s.id = ps.song_id AND s.owner_id = (SELECT id FROM chosen_legacy_owner));
DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM playlist_song WHERE owner_id IS NULL) THEN
        RAISE EXCEPTION 'Legacy memberships have inconsistent owners; transaction rolled back';
    END IF;
END $$;
COMMIT;
