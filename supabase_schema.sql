-- BDEPL SAFETY ORG TREE (Supabase Project: kiqiozgvotiqdpiuafhg)
-- Shared schema for BD SafetyOps Android App & Web Portal
-- Run this script once in Supabase Dashboard -> SQL Editor -> New Query.

-- 1. Organization Tree / Team Members
create table if not exists public.org_members (
    id text primary key,
    user_id text not null,
    display_name text not null default '',
    email text not null default '',
    role text not null default 'OPERATOR',
    employee_code text not null default '',
    assigned_zone text not null default 'PLANT_10KM',
    shift_preference text not null default 'SHIFT_A',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 2. Daily Shift Logs (Attendance & PPE Check-in)
create table if not exists public.shift_logs (
    id text primary key,
    user_id text not null,
    member_name text not null default '',
    employee_code text not null default '',
    shift text not null default 'SHIFT_A',
    zone text not null default 'PLANT_10KM',
    shift_date text not null,
    ppe_confirmed boolean not null default true,
    status text not null default 'CHECKED_IN',
    notes text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 3. Safety & Near-Miss Reports (with optional photo proof)
create table if not exists public.safety_reports (
    id text primary key,
    user_id text not null,
    reporter_name text not null default '',
    report_type text not null default 'NEAR_MISS',
    severity text not null default 'MEDIUM',
    location text not null default '',
    title text not null default '',
    description text not null default '',
    immediate_action text not null default '',
    supervisor_note text not null default '',
    target_date text not null default '',
    photo_base64 text not null default '',
    photo_caption text not null default '',
    status text not null default 'OPEN',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 4. Compliance Audits (PESO, Tata Steel, BMU Vehicle, Magazine, PPE)
create table if not exists public.compliance_checks (
    id text primary key,
    user_id text not null,
    inspector_name text not null default '',
    category text not null default 'PESO_EXPLOSIVES',
    site_location text not null default '',
    permit_ref text not null default '',
    passed_count integer not null default 0,
    total_count integer not null default 10,
    status text not null default 'COMPLIANT',
    notes text not null default '',
    verifier_note text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 5. Tools Inspection & Tagging Register (Green / Amber / Red LOTO)
create table if not exists public.tools (
    id text primary key,
    user_id text not null,
    asset_code text not null default '',
    tool_name text not null default '',
    category text not null default 'CHARGING_HOSE',
    tag_status text not null default 'TAG_OK_GREEN',
    assigned_site text not null default '',
    assigned_to text not null default '',
    last_inspected_by text not null default '',
    condition_note text not null default '',
    next_due_date text not null default '',
    photo_base64 text not null default '',
    photo_caption text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 6. SME Bulk Explosives Dispatch Logs
create table if not exists public.dispatches (
    id text primary key,
    user_id text not null,
    operator_name text not null default '',
    trip_code text not null default '',
    vehicle_no text not null default '',
    mine_site text not null default '',
    bench_code text not null default '',
    driver_name text not null default '',
    product_grade text not null default 'SME_MATRIX',
    quantity_tonnes double precision not null default 0,
    escort_verified boolean not null default true,
    status text not null default 'DISPATCHED',
    notes text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 7. Daily Blast Report, Sales, Invoice & Tata Steel GRN
create table if not exists public.blast_reports (
    id text primary key,
    user_id text not null,
    reporter_name text not null default '',
    blast_date text not null,
    mine_site text not null default '',
    bench_code text not null default '',
    supplied_tonnes double precision not null default 0,
    blasted_tonnes double precision not null default 0,
    sales_tonnes double precision not null default 0,
    sale_amount_inr double precision not null default 0,
    invoice_no text not null default '',
    invoice_date text not null default '',
    grn_no text not null default '',
    payment_status text not null default 'PENDING',
    payment_ref text not null default '',
    notes text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 8. Manpower, Attendance, Payroll, PF/ESI & Exit No-Dues / FnF Register
create table if not exists public.manpower_records (
    id text primary key,
    user_id text not null,
    employee_name text not null default '',
    employee_code text not null default '',
    designation text not null default '',
    phone text not null default '',
    assigned_zone text not null default 'PLANT_10KM',
    joining_date text not null default '',
    pay_month text not null,
    uan_pf_no text not null default '',
    esic_no text not null default '',
    days_present integer not null default 0,
    total_month_days integer not null default 30,
    gross_pay_inr double precision not null default 0,
    pf_contribution_inr double precision not null default 0,
    esi_contribution_inr double precision not null default 0,
    net_pay_inr double precision not null default 0,
    payment_status text not null default 'PENDING',
    employment_status text not null default 'ACTIVE',
    exit_date text not null default '',
    no_dues_cleared boolean not null default false,
    fnf_status text not null default 'NA',
    fnf_amount_inr double precision not null default 0,
    remarks text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 9. Work Assignments & Flagged App Notices (Daily / Weekly / One-Time)
create table if not exists public.work_tasks (
    id text primary key,
    user_id text not null,
    assigned_by_name text not null default '',
    assignee_name text not null default '',
    assignee_email text not null default '',
    title text not null,
    instructions text not null default '',
    frequency text not null default 'DAILY',
    priority text not null default 'NORMAL',
    due_date text not null default '',
    notice_flag boolean not null default true,
    status text not null default 'OPEN',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 10. Team Chat & Complaints (WhatsApp-style team discussion, separate from daily work logs)
create table if not exists public.team_chat (
    id text primary key,
    user_id text not null,
    sender_name text not null default '',
    sender_job_role text not null default 'OPERATOR',
    message_type text not null default 'GENERAL',
    message_text text not null default '',
    photo_base64 text not null default '',
    storage_path text not null default '',
    resolved boolean not null default false,
    admin_reply text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 11. Unified Master Register (ALL inquiries & logs in ONE single table for easy Excel/CSV export)
create table if not exists public.master_register (
    id text primary key,
    user_id text not null,
    module text not null,
    record_date text not null,
    member_name text not null default '',
    zone_site text not null default '',
    ref_title text not null default '',
    status text not null default '',
    priority_or_tag text not null default '',
    details_notes text not null default '',
    photo_attached boolean not null default false,
    updated_at timestamptz not null default now()
);

-- Helpful indexes for dashboard queries on your website
create index if not exists idx_shift_logs_date on public.shift_logs (shift_date desc);
create index if not exists idx_safety_reports_status on public.safety_reports (status, created_at desc);
create index if not exists idx_compliance_status on public.compliance_checks (status, created_at desc);
create index if not exists idx_tools_tag_status on public.tools (tag_status);
create index if not exists idx_dispatches_status on public.dispatches (status, created_at desc);
create index if not exists idx_blast_reports_date on public.blast_reports (blast_date desc, payment_status);
create index if not exists idx_manpower_month on public.manpower_records (pay_month desc, employment_status);
create index if not exists idx_work_tasks_status on public.work_tasks (notice_flag, status, due_date desc);
create index if not exists idx_team_chat_created on public.team_chat (created_at desc, message_type);
create index if not exists idx_master_register_module_date on public.master_register (module, record_date desc);

-- Enable Row Level Security (RLS) on every table
alter table public.org_members enable row level security;
alter table public.shift_logs enable row level security;
alter table public.safety_reports enable row level security;
alter table public.compliance_checks enable row level security;
alter table public.tools enable row level security;
alter table public.dispatches enable row level security;
alter table public.blast_reports enable row level security;
alter table public.manpower_records enable row level security;
alter table public.work_tasks enable row level security;
alter table public.team_chat enable row level security;
alter table public.master_register enable row level security;

-- 12. Supabase Storage Bucket for operational photos (Safety, Tools, Team Chat)
-- Personal ID proof / Aadhaar photos are NEVER uploaded to this shared bucket.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('safety-ops-media', 'safety-ops-media', false, 5242880, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do nothing;

-- IMPORTANT SECURITY NOTE:
-- The Android app uses a Supabase publishable key + Firebase Auth ID token (Bearer JWT).
-- Do NOT grant unrestricted public write access in production.
-- Recommended setup:
--   1. Supabase Dashboard -> Authentication -> Third-Party Auth -> Add Firebase (project_id: gen-lang-client-0820374843).
--   2. Add RLS policies on the tables above and on storage.objects (bucket_id = 'safety-ops-media')
--      requiring auth.role() = 'authenticated' (and supervisor email claim for admin edits).
--   3. Keep SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets panel (never commit real keys).

