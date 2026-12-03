// Retry transient HTTP failures within the guest's attempt limit. One deadline covers the whole call.
export async function boundedFetch(url, policy, signal) {
  const deadline = AbortSignal.timeout(policy.fetchDeadline());
  const combined = AbortSignal.any([signal, deadline]);
  let attempt = 0;
  while (true) {
    if (combined.aborted) return { state: signal.aborted ? 'cancelled' : 'timeout', attempt };
    attempt++;
    try {
      const response = await fetch(url, { credentials: 'omit', signal: combined });
      const text = await response.text();
      if (response.ok) return { state: text, attempt };
      if (!policy.retryStatus(response.status, attempt)) return { state: 'HTTP ' + response.status, attempt };
    } catch (error) {
      if (!combined.aborted) throw error;
      return { state: signal.aborted ? 'cancelled' : 'timeout', attempt };
    }
  }
}
