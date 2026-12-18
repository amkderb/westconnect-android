-- WestConnect SQL v24: private DM extras (run after v23)
-- Safe to re-run: every statement is idempotent.

alter table public.messages add column if not exists edited_at timestamptz;
alter table public.messages add column if not exists seen_at timestamptz;
alter table public.messages add column if not exists reply_to bigint references public.messages(id) on delete set null;
alter table public.messages add column if not exists file_url text;
alter table public.messages add column if not exists file_name text;
alter table public.messages add column if not exists pinned boolean not null default false;
alter table public.messages add column if not exists answered boolean not null default false;

alter table public.subjects add column if not exists typing_uid uuid;
alter table public.subjects add column if not exists typing_at timestamptz;

create table if not exists public.message_reactions (
  message_id bigint not null references public.messages(id) on delete cascade,
  uid uuid not null default auth.uid(),
  emoji text not null,
  created_at timestamptz not null default now(),
  primary key (message_id, uid)
);

alter table public.message_reactions enable row level security;

drop policy if exists message_reactions_read on public.message_reactions;
create policy message_reactions_read on public.message_reactions
for select using (
  exists (
    select 1 from public.messages m
    where m.id = message_id
      and (
        m.sender_uid = auth.uid()
        or public.is_admin()
        or exists (
          select 1 from public.subjects s
          where s.id = m.subject_id and s.helper_uid = auth.uid()
        )
      )
  )
);

drop policy if exists message_reactions_insert on public.message_reactions;
create policy message_reactions_insert on public.message_reactions
for insert with check (uid = auth.uid());

drop policy if exists message_reactions_update on public.message_reactions;
create policy message_reactions_update on public.message_reactions
for update using (uid = auth.uid()) with check (uid = auth.uid());

drop policy if exists message_reactions_delete on public.message_reactions;
create policy message_reactions_delete on public.message_reactions
for delete using (uid = auth.uid());

-- Senders can edit/delete their own messages; helper/admin can update flags (seen_at, pinned, answered)
drop policy if exists messages_update_sender on public.messages;
create policy messages_update_sender on public.messages
for update using (sender_uid = auth.uid()) with check (sender_uid = auth.uid());

drop policy if exists messages_update_helper on public.messages;
create policy messages_update_helper on public.messages
for update using (
  public.is_admin()
  or exists (
    select 1 from public.subjects s
    where s.id = subject_id and s.helper_uid = auth.uid()
  )
) with check (
  public.is_admin()
  or exists (
    select 1 from public.subjects s
    where s.id = subject_id and s.helper_uid = auth.uid()
  )
);

drop policy if exists messages_select_readers on public.messages;
create policy messages_select_readers on public.messages
for select using (
  sender_uid = auth.uid()
  or public.is_admin()
  or exists (
    select 1 from public.subjects s
    where s.id = subject_id and s.helper_uid = auth.uid()
  )
);

-- Typing fields on subjects: any signed-in member of the class may update
drop policy if exists subjects_typing_update on public.subjects;
create policy subjects_typing_update on public.subjects
for update using (auth.uid() is not null) with check (auth.uid() is not null);
