// Called from a Wasm request; the document's permissions policy applies to getPorts().
export async function grantedPorts(serial) {
  if (!serial) return -1;
  try {
    return (await serial.getPorts()).length;
  } catch (error) {
    if (error.name === 'SecurityError' || error.name === 'NotAllowedError') return -4;
    throw error;
  }
}
