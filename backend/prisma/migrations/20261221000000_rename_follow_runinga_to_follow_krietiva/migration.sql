-- AlterEnum
-- Rename RequirementType enum value from FOLLOW_RUNINGA to FOLLOW_KRIETIVA
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM pg_enum e
        JOIN pg_type t ON t.oid = e.enumtypid
        WHERE t.typname = 'RequirementType'
          AND e.enumlabel = 'FOLLOW_RUNINGA'
    ) THEN
        ALTER TYPE "RequirementType" RENAME VALUE 'FOLLOW_RUNINGA' TO 'FOLLOW_KRIETIVA';
    END IF;
END $$;
