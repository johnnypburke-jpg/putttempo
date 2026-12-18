/**
 * Home Adjunct Curriculum — iPad PWA -> Google Sheet & Drive Sync
 *
 * Attach this script to: "Home Adjunct Curriculum — Progress & Checkpoint Tracker"
 * (Extensions -> Apps Script -> paste this file -> Deploy -> New deployment -> Web app)
 * Execute as: Me | Who has access: Anyone
 */

function doGet(e) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  return jsonOut({
    ok: true,
    sheet: ss.getName(),
    time: new Date().toISOString()
  });
}

function doPost(e) {
  try {
    var body = JSON.parse((e && e.postData && e.postData.contents) || '{}');
    var ss = SpreadsheetApp.getActiveSpreadsheet();
    var saved = 0;

    if (body.action === 'bulk' && body.data) {
      ['fg', 'k', 'y'].forEach(function (track) {
        var map = body.data[track];
        if (!map) return;
        Object.keys(map).forEach(function (k) {
          var item = map[k];
          if (!item || !item.lesson) return;
          upsertSessionRow_(ss, {
            track: track,
            trackName: trackLabel_(track),
            lesson: item.lesson,
            when: item.when || ('Lesson ' + item.lesson),
            recs: item.recs || {},
            pos: item.pos || {},
            sw: item.sw || {},
            summary: item.summary || '',
            rules: item.rules || [],
            updatedAt: item.updatedAt || Date.now()
          });
          saved++;
        });
        writeDriveBackup_(ss, track, map);
      });
    } else if (body.track && body.lesson) {
      upsertSessionRow_(ss, body);
      updateGateTracker_(ss, body);
      mergeDriveBackup_(ss, body);
      saved = 1;
    }

    return jsonOut({ ok: true, saved: saved, time: new Date().toISOString() });
  } catch (err) {
    return jsonOut({ ok: false, error: String(err) });
  }
}

function jsonOut(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}

function trackLabel_(kid) {
  if (kid === 'fg') return 'First Grade(ish)';
  if (kid === 'k') return 'Kindergarten(ish)';
  if (kid === 'y') return 'Three(ish)';
  return kid;
}

function upsertSessionRow_(ss, p) {
  var sh = ss.getSheetByName('Session Log');
  if (!sh) {
    sh = ss.insertSheet('Session Log');
    sh.appendRow(['Key', 'Updated', 'Track', 'Lesson', 'When', 'Switches', 'Summary', 'Raw JSON']);
    sh.setFrozenRows(1);
  }
  var key = p.track + ':L' + p.lesson;
  var vals = sh.getDataRange().getValues();
  var rowIdx = -1;
  for (var i = 1; i < vals.length; i++) {
    if (vals[i][0] === key) { rowIdx = i + 1; break; }
  }
  var recObj = {
    track: p.track,
    lesson: p.lesson,
    recs: p.recs || {},
    pos: p.pos || {},
    sw: p.sw || {},
    updatedAt: p.updatedAt || Date.now()
  };
  var row = [
    key,
    new Date(recObj.updatedAt),
    p.trackName || trackLabel_(p.track),
    p.lesson,
    p.when || '',
    JSON.stringify(recObj.sw),
    p.summary || '',
    JSON.stringify(recObj)
  ];
  if (rowIdx > 0) {
    sh.getRange(rowIdx, 1, 1, row.length).setValues([row]);
  } else {
    sh.appendRow(row);
  }
}

function scoreMap_(recs, id) {
  var r = recs && recs[id];
  if (!r || typeof r !== 'object') return null;
  var got = 0, tot = 0;
  Object.keys(r).forEach(function (k) {
    tot++;
    if (r[k] === 1) got++;
  });
  return tot ? { got: got, tot: tot } : null;
}

function updateGateTracker_(ss, p) {
  var sh = ss.getSheets()[0];
  var data = sh.getDataRange().getValues();
  var recs = p.recs || {};

  function setRowMatch(learnerText, lessonHint, scoreText, passed) {
    for (var i = 0; i < data.length; i++) {
      var a = String(data[i][0] || '');
      var b = String(data[i][1] || '');
      if (a.indexOf(learnerText) !== -1 && b.indexOf(lessonHint) !== -1) {
        sh.getRange(i + 1, 5).setValue(scoreText); // Col E: Assessed Score
        sh.getRange(i + 1, 6).setValue(passed ? 'Passed' : 'Repeat'); // Col F: Status
        return;
      }
    }
  }

  if (p.track === 'fg' && p.lesson === 4) {
    var rob = scoreMap_(recs, 'rob');
    var spd = scoreMap_(recs, 'speed');
    if (rob || spd) {
      var txt = (rob ? 'Robot ' + rob.got + '/' + rob.tot : '') +
                (rob && spd ? '; ' : '') +
                (spd ? 'Quick ' + spd.got + '/' + spd.tot : '');
      var ok = (!rob || rob.got >= 7) && (!spd || spd.got >= 8) && (rob && spd);
      setRowMatch('First Grade(ish)', 'Lesson 04', txt, ok);
    }
  } else if (p.track === 'fg' && p.lesson === 8) {
    var rob8 = scoreMap_(recs, 'rob');
    var spd8 = scoreMap_(recs, 'speed');
    if (rob8 || spd8) {
      var txt8 = (rob8 ? 'Robot ' + rob8.got + '/' + rob8.tot : '') +
                 (rob8 && spd8 ? '; ' : '') +
                 (spd8 ? 'Quick ' + spd8.got + '/' + spd8.tot : '');
      var ok8 = (!rob8 || rob8.got >= 7) && (!spd8 || spd8.got >= 8) && (rob8 && spd8);
      setRowMatch('First Grade(ish)', 'Lesson 08', txt8, ok8);
    }
  } else if (p.track === 'fg' && p.lesson === 10) {
    var spd10 = scoreMap_(recs, 'speed');
    if (spd10) {
      setRowMatch('First Grade(ish)', 'Lesson 10', 'Quick ' + spd10.got + '/' + spd10.tot, spd10.got >= 10);
    }
  } else if (p.track === 'k' && p.lesson === 1) {
    var ath = scoreMap_(recs, 'athumbs');
    if (ath) {
      setRowMatch('Kindergarten(ish)', 'Lesson 01-02', '/a/ ' + ath.got + '/' + ath.tot, ath.got >= 5);
    }
  } else if (p.track === 'y' && p.lesson >= 1 && p.lesson <= 4) {
    var bear = scoreMap_(recs, 'bear');
    if (bear) {
      setRowMatch('Three(ish)', 'Lesson 01-04', 'Bear ' + bear.got + '/' + bear.tot, bear.got >= 2);
    }
  }
}

function getBackupFolder_(ss) {
  var file = DriveApp.getFileById(ss.getId());
  var parents = file.getParents();
  var parent = parents.hasNext() ? parents.next() : DriveApp.getRootFolder();
  var it = parent.getFoldersByName('Results Backups');
  return it.hasNext() ? it.next() : parent.createFolder('Results Backups');
}

function mergeDriveBackup_(ss, p) {
  var folder = getBackupFolder_(ss);
  var fname = p.track + '-latest.json';
  var files = folder.getFilesByName(fname);
  var obj = {};
  var existing = null;
  if (files.hasNext()) {
    existing = files.next();
    try { obj = JSON.parse(existing.getBlob().getDataAsString() || '{}'); } catch (e) { obj = {}; }
  }
  obj['L' + p.lesson] = {
    track: p.track,
    lesson: p.lesson,
    recs: p.recs || {},
    pos: p.pos || {},
    sw: p.sw || {},
    updatedAt: p.updatedAt || Date.now()
  };
  var content = JSON.stringify(obj, null, 2);
  if (existing) existing.setContent(content);
  else folder.createFile(fname, content, MimeType.PLAIN_TEXT);
}

function writeDriveBackup_(ss, track, map) {
  var folder = getBackupFolder_(ss);
  var fname = track + '-latest.json';
  var files = folder.getFilesByName(fname);
  var content = JSON.stringify(map, null, 2);
  if (files.hasNext()) files.next().setContent(content);
  else folder.createFile(fname, content, MimeType.PLAIN_TEXT);
}
