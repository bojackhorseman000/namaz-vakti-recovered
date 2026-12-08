// Uses the phone's existing imported/default calendar and tracker.
(function () {
  if (window.__wearSyncV1 || !window.WearSync) return;
  window.__wearSyncV1 = true;
  var keys = ["sabah","sabah_sonu","ogle","ikindi","aksam","yatsi","yatsi_sonu"];
  var farz = ["sabah","ogle","ikindi","aksam","yatsi"];
  function publish() {
    if (document.hidden) return;
    try {
      var today = todayIso();
      var until = addDaysIso(today, 179);
      var records = DATA.filter(function(r) {
        return r && r.date >= today && r.date <= until;
      }).sort(function(a,b) { return a.date.localeCompare(b.date); }).map(function(r) {
        var row = {date:r.date};
        keys.forEach(function(k) { if (typeof r[k] === "string" && /^([01]\d|2[0-3]):[0-5]\d$/.test(r[k])) row[k] = r[k]; });
        return row;
      });
      var done = {};
      farz.forEach(function(k) { done[k] = !!((tracker[today] || {})[k]); });
      var zone = Intl.DateTimeFormat().resolvedOptions().timeZone || "Asia/Istanbul";
      window.WearSync.publishSnapshot(JSON.stringify({
        schema:1, city:"Kayseri", zone:zone, trackerDate:today, done:done, records:records
      }));
    } catch (e) { console.warn("Wear sync:", e); }
  }
  // Preserve existing save behavior; poll as fallback for calendar imports.
  var originalSave = window.save;
  if (typeof originalSave === "function") {
    window.save = function () {
      var result = originalSave.apply(this, arguments);
      publish();
      return result;
    };
  }
  document.addEventListener("visibilitychange", publish);
  window.addEventListener("pageshow", publish);
  setInterval(publish, 15000);
  publish();
})();
