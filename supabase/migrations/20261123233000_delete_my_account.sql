-- LGPD art. 18, VI: self-service erasure of the account. One transaction removes the
-- caller's whole collection tree (items, operations, devices, conflicts and link plans
-- all cascade from collections) and the credential row in auth.users.
--
-- Ownership is derived from auth.uid() only; no client-supplied id is trusted. This is the
-- only API entry point allowed to touch the auth schema, and it runs as the migration
-- owner. If that role cannot delete from auth.users the whole call fails and nothing is
-- erased, so a partial deletion is never reported as success.

create function public.delete_my_account()
  returns jsonb
  language plpgsql
  security definer
  set search_path = public, pg_temp
as $$
declare
  v_owner uuid := auth.uid();
begin
  if v_owner is null then
    raise exception 'not authenticated';
  end if;

  delete from public.collections where owner = v_owner;

  -- GoTrue side tables (identities, sessions, refresh tokens) cascade from this row.
  delete from auth.users where id = v_owner;

  return jsonb_build_object('status', 'deleted');
end;
$$;

revoke execute on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_account() to authenticated;
