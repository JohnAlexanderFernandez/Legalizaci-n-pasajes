
function printReport() {
  const profile = saveProfile(false);
  const start = el("reportStart").value;
  const end = el("reportEnd").value;

  const trips = readTrips()
    .filter((trip) => (!start || trip.date >= start) && (!end || trip.date <= end))
    .sort((a, b) => a.date.localeCompare(b.date));

  const total = trips.reduce((sum, trip) => sum + trip.amount, 0);
  const advance = profile.hasAdvance ? profile.advanceAmount : 0;
  const balance = advance - total;

  el("printDetails").innerHTML = `
    <p><strong>Empleado:</strong> ${escapeHtml(profile.employee || "")}</p>
    <p><strong>Periodo:</strong> ${escapeHtml(start)} a ${escapeHtml(end)}</p>
    <p><strong>Anticipo:</strong> ${money(advance)} &nbsp;
    <strong>Fecha:</strong> ${escapeHtml(profile.advanceDate || "")}</p>
    <table>
      <thead>
        <tr>
          <th>Fecha</th>
          <th>Lugar</th>
          <th>Descripcion</th>
          <th>Valor</th>
        </tr>
      </thead>
      <tbody>
        ${trips.map((trip) => `
          <tr>
            <td>${escapeHtml(trip.date)}</td>
            <td>${escapeHtml(trip.place)}</td>
            <td>${escapeHtml(trip.description)}</td>
            <td>${money(trip.amount)}</td>
          </tr>
        `).join("")}
      </tbody>
    </table>
    <p><strong>Total:</strong> ${money(total)}</p>
    <p><strong>Saldo:</strong> ${money(balance)}</p>
  `;

  el("printArea").hidden = false;
  document.title = `Reporte pasajes ${end || ""}`;

  // Abrir la impresión directamente, sin setTimeout.
  window.print();
}
