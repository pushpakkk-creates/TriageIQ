const base = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
export const session = {
  get: () => { try { return JSON.parse(localStorage.getItem('triageiq.session') || 'null'); } catch { return null; } },
  set: value => localStorage.setItem('triageiq.session', JSON.stringify(value)),
  clear: () => localStorage.removeItem('triageiq.session')
};
export async function request(path, options = {}) {
  const auth = session.get();
  const headers = new Headers(options.headers || {});
  if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json');
  if (auth?.accessToken) headers.set('Authorization', `${auth.tokenType || 'Bearer'} ${auth.accessToken}`);
  let response;
  try { response = await fetch(`${base}${path}`, { ...options, headers }); }
  catch { throw new Error(`Cannot reach the API at ${base || window.location.origin}. Check that the backend is running and VITE_API_BASE_URL is correct.`); }
  if (response.status === 204) return null;
  const text = await response.text();
  let data; try { data = text ? JSON.parse(text) : null; } catch { data = text; }
  if (!response.ok) {
    if (response.status === 401 && auth && !path.startsWith('/api/auth/')) {
      session.clear();
      window.dispatchEvent(new Event('triageiq:session-expired'));
    }
    const fields = data?.fieldErrors?.map(e => `${e.field}: ${e.message}`).join(' · ');
    throw new Error(fields || data?.message || data?.error || (typeof data === 'string' ? data : `Request failed (${response.status})`));
  }
  return data;
}
const json = (method, body) => ({ method, body: JSON.stringify(body) });
const q = values => { const params = new URLSearchParams(); Object.entries(values || {}).forEach(([k,v]) => { if (v !== '' && v !== null && v !== undefined) params.set(k, v); }); return params.toString(); };
export const api = {
  registerCustomer: body => request('/api/auth/customer/register', json('POST', body)),
  login: (role, body) => request(`/api/auth/${role.toLowerCase()}/login`, json('POST', body)),
  bootstrapAdmin: (body, key) => request('/api/auth/admin/bootstrap', { ...json('POST', body), headers: { 'X-Setup-Key': key } }),
  bootstrapAvailable: () => request('/api/auth/admin/bootstrap/available'),
  changePassword: body => request('/api/auth/change-password', json('POST', body)),
  currentUser: () => request('/api/auth/profile'),
  updateProfile: body => request('/api/auth/profile', json('PATCH', body)),
  createTicket: body => request('/tickets', json('POST', body)),
  myTickets: page => request(`/tickets/my?${q({page,size:20,sort:'createdAt,desc'})}`),
  ticket: id => request(`/tickets/${id}`), history: id => request(`/tickets/${id}/status-history`),
  editTicket: (id, body) => request(`/tickets/${id}`, json('PATCH', body)),
  closeTicket: (id, reason) => request(`/tickets/${id}/close?${q({reason})}`, { method:'PATCH' }),
  requestChat: id => request(`/tickets/${id}/chat-request`, { method:'POST' }),
  acceptChat: id => request(`/agent/tickets/${id}/chat-request/accept`, { method:'POST' }),
  reopenTicket: (id, reason) => request(`/tickets/${id}/reopen?${q({reason})}`, { method:'PATCH' }),
  messages: id => request(`/tickets/${id}/messages`), sendMessage: (id, content) => request(`/tickets/${id}/messages`, json('POST',{ticketId:Number(id),content})),
  sendStompMessage: (client,id,content) => client.publish({destination:`/app/chat.send/${id}`,body:JSON.stringify({ticketId:Number(id),content})}),
  searchTickets: params => request(`/agent/tickets/search?${q(params)}`), unassigned: () => request('/agent/tickets/unassigned'),
  claim: id => request(`/agent/tickets/${id}/claim`, json('POST',{})), status: (id,body) => request(`/agent/tickets/${id}/status`,json('PATCH',body)),
  suggest: id => request(`/agent/tickets/${id}/reply-suggestions`,json('POST',{})), pendingSuggestion: id => request(`/agent/tickets/${id}/reply-suggestions/pending`),
  editSuggestion: (id,editedReply) => request(`/agent/reply-suggestions/${id}`,json('PUT',{editedReply})),
  acceptSuggestion: id => request(`/agent/reply-suggestions/${id}/accept`,json('POST',{})), rejectSuggestion: id => request(`/agent/reply-suggestions/${id}/reject`,json('POST',{})),
  classify: id => request(`/agent/tickets/${id}/classify`,json('POST',{})), classification: id => request(`/agent/tickets/${id}/classification`),
  agents: departmentId => request(`/admin/users/agents?${q({departmentId})}`),
  staff: departmentId => request(`/admin/users/staff?${q({departmentId})}`),
  createAgent: body => request('/admin/users/agents',json('POST',body)).then(()=>true), createAdmin: body => request('/admin/users/admins',json('POST',body)).then(()=>true),
  enableUser: (id,enabled) => request(`/admin/users/${id}/enabled?${q({enabled})}`,{method:'PATCH'}).then(()=>true), assignDepartment: (id,departmentId) => request(`/admin/users/${id}/department?${q({departmentId})}`,{method:'PATCH'}),
  departments: params => request(`/admin/departments?${q(params)}`), createDepartment: body => request('/admin/departments',json('POST',body)), updateDepartment: (id,body) => request(`/admin/departments/${id}`,json('PUT',body)), deleteDepartment: id => request(`/admin/departments/${id}`,{method:'DELETE'}),
  categories: params => request(`/admin/categories?${q(params)}`), createCategory: body => request('/admin/categories',json('POST',body)), updateCategory: (id,body) => request(`/admin/categories/${id}`,json('PUT',body)), activateCategory: (id,active) => request(`/admin/categories/${id}/active?${q({active})}`,{method:'PATCH'}),
  needingReview: () => request('/admin/tickets/needing-review'), overrideClassification: (id,categoryId,priority) => request(`/admin/tickets/${id}/classification/override?${q({categoryId,priority})}`,json('POST',{})), assignAgent: (id,agentId) => request(`/admin/tickets/${id}/assign-agent?${q({agentId})}`,json('POST',{}))
};
