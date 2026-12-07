-- Add TODO value to PostgreSQL task_type enum for Automation Studio and CRM tasks
ALTER TYPE task_type ADD VALUE IF NOT EXISTS 'TODO';
