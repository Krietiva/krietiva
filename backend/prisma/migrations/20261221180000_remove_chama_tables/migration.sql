-- Remove all Chama tables
-- This migration removes the entire Chama feature from the database

BEGIN;

-- Drop Chama Tables (in dependency order - child tables first)
DROP TABLE IF EXISTS chama_vote CASCADE;
DROP TABLE IF EXISTS chama_secondment CASCADE;
DROP TABLE IF EXISTS chama_nomination CASCADE;
DROP TABLE IF EXISTS chama_election CASCADE;
DROP TABLE IF EXISTS chama_defaulter CASCADE;
DROP TABLE IF EXISTS chama_transaction CASCADE;
DROP TABLE IF EXISTS chama_payout_approval CASCADE;
DROP TABLE IF EXISTS chama_payout CASCADE;
DROP TABLE IF EXISTS chama_cycle CASCADE;
DROP TABLE IF EXISTS chama_contribution CASCADE;
DROP TABLE IF EXISTS chama_member CASCADE;
DROP TABLE IF EXISTS chama_wallet CASCADE;
DROP TABLE IF EXISTS chama CASCADE;

COMMIT;
