(function () {
  var NUMBER = 0;
  var TEXT = 1;
  var MISSING = 2;
  function keyOf(cell) {
    var written = cell.getAttribute('data-sort');
    if (written === null) {
      return {kind: TEXT, text: cell.textContent.trim().toLowerCase()};
    }
    return written === '' ? {kind: MISSING} : {kind: NUMBER, number: parseFloat(written)};
  }
  function compare(a, b, direction) {
    if (a.kind === MISSING || b.kind === MISSING) {
      return a.kind === b.kind ? 0 : (a.kind === MISSING ? 1 : -1);
    }
    if (a.kind !== b.kind) {
      return (a.kind - b.kind) * direction;
    }
    return (a.kind === NUMBER ? a.number - b.number : a.text.localeCompare(b.text)) * direction;
  }
  function sortBy(table, header, direction) {
    var rows = Array.prototype.filter.call(table.rows, function (row) { return !row.querySelector('th'); });
    var keyed = rows.map(function (row) { return {row: row, key: keyOf(row.cells[header.cellIndex])}; });
    keyed.sort(function (a, b) { return compare(a.key, b.key, direction); });
    keyed.forEach(function (entry) { entry.row.parentNode.appendChild(entry.row); });
    Array.prototype.forEach.call(table.querySelectorAll('th'), function (other) {
      other.removeAttribute('aria-sort');
    });
    header.setAttribute('aria-sort', direction === 1 ? 'ascending' : 'descending');
  }
  Array.prototype.forEach.call(document.querySelectorAll('table'), function (table) {
    Array.prototype.forEach.call(table.querySelectorAll('th button'), function (button) {
      var header = button.parentNode;
      button.addEventListener('click', function () {
        sortBy(table, header, header.getAttribute('aria-sort') === 'ascending' ? -1 : 1);
      });
    });
  });
}());
