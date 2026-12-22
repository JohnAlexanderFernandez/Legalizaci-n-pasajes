"use strict";

const STORAGE_PROFILE = "pasajes.profile.v1";
const STORAGE_TRIPS = "pasajes.trips.v1";

const iso = (date) => date.toISOString().slice(0, 10);
const today = new Date();
const startDefault = new Date(today);
startDefault.setDate(startDefault.getDate() - 14);

const el = (id) => document.getElementById(id);
const money = (value) => new Intl.NumberFormat("es-CO", {
  style: "currency", currency: "COP", maximumFractionDigits: 0
}).format(value);

function readProfile() {
  return JSON.parse(localStorage.getItem(STORAGE_PROFILE) || "{}");
}

function readTrips() {
  return JSON.parse(localStorage.getItem(STORAGE_TRIPS) || "[]");
}

function saveProfile(showMessage = true) {
  const profile = {
    employee: el("employee").value.trim(),
    hasAdvance: el("hasAdvance").checked,
    advanceAmount: el("hasAdvance").checked ? Number(el("advanceAmount").value || 0) : 0,
    advanceDate: el("hasAdvance").checked ? el("advanceDate").value : ""
  };
  localStorage.setItem(STORAGE_PROFILE, JSON.stringify(profile));
  if (showMessage) alert("Datos guardados.");
  return profile;
}

function loadProfile() {
  const profile = readProfile();
  el("employee").value = profile.employee || "";
  el("hasAdvance").checked = Boolean(profile.hasAdvance);
  el("advanceAmount").value = profile.advanceAmount || "";
  el("advanceDate").value = profile.advanceDate || iso(today);
  el("advanceFields").classList.toggle("hidden", !profile.hasAdvance);
}

function renderTrips() {
  const trips = readTrips();
  const total = trips.reduce((sum, trip) => sum + trip.amount, 0);
  el("summary").textContent = `${trips.length} pasaje${trips.length === 1 ? "" : "s"} - ${money(total)}`;
  el("trips").innerHTML = "";
  trips.forEach((trip) => {
    const item = document.createElement("div");
    item.className = "trip";
    item.innerHTML = `<div class="trip-main"><strong>${escapeHtml(trip.place)}</strong><br>
      ${escapeHtml(trip.date)} - ${money(trip.amount)}<br>
      <small>${escapeHtml(trip.description)}</small></div>`;
    const remove = document.createElement("button");
    remove.className = "danger";
    remove.type = "button";
    remove.textContent = "Eliminar";
    remove.setAttribute("aria-label", "Eliminar pasaje");
    remove.addEventListener("click", () => {
      if (!confirm("¿Eliminar este pasaje?")) return;
      localStorage.setItem(STORAGE_TRIPS, JSON.stringify(readTrips().filter((item) => item.id !== trip.id)));
      renderTrips();
    });
    item.appendChild(remove);
    el("trips").appendChild(item);
  });
}

function escapeHtml(value) {
  const span = document.createElement("span");
  span.textContent = value;
  return span.innerHTML;
}

function addTrip() {
  const tripDate = el("tripDate").value;
  const place = el("place").value.trim();
  const amount = Number(el("amount").value);
  const description = el("description").value.trim();
  if (!tripDate || !place || !amount || amount < 0 || !description) {
    alert("Completa fecha, lugar, valor y descripcion.");
    return;
  }
  const trips = readTrips();
  trips.push({ id: crypto.randomUUID ? crypto.randomUUID() : String(Date.now()), date: tripDate, place, amount, description });
  localStorage.setItem(STORAGE_TRIPS, JSON.stringify(trips));
  el("place").value = "";
  el("amount").value = "";
  el("description").value = "";
  renderTrips();
  alert("Pasaje guardado.");
}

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
    <p><strong>Anticipo:</strong> ${money(advance)} &nbsp; <strong>Fecha:</strong> ${escapeHtml(profile.advanceDate || "")}</p>
    <table><thead><tr><th>Fecha</th><th>Lugar</th><th>Descripcion</th><th>Valor</th></tr></thead>
    <tbody>${trips.map((trip) => `<tr><td>${escapeHtml(trip.date)}</td><td>${escapeHtml(trip.place)}</td>
      <td>${escapeHtml(trip.description)}</td><td>${money(trip.amount)}</td></tr>`).join("")}</tbody></table>
    <p><strong>Total:</strong> ${money(total)}</p>
    <p><strong>Saldo:</strong> ${money(balance)}</p>`;
  el("printArea").hidden = false;
  document.title = `Reporte pasajes ${end || ""}`;
  setTimeout(() => window.print(), 100);
}

const style = document.createElement("style");
style.textContent = `table{width:100%;border-collapse:collapse}th,td{border:1px solid #9ab0b7;padding:6px;text-align:left;font-size:13px}th{background:#e7eff1}`;
document.head.appendChild(style);

el("hasAdvance").addEventListener("change", () => el("advanceFields").classList.toggle("hidden", !el("hasAdvance").checked));
el("saveProfile").addEventListener("click", () => saveProfile(true));
el("addTrip").addEventListener("click", addTrip);
el("printReport").addEventListener("click", printReport);

el("tripDate").value = iso(today);
el("reportStart").value = iso(startDefault);
el("reportEnd").value = iso(today);
loadProfile();
renderTrips();

if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => navigator.serviceWorker.register("./sw.js"));
}
