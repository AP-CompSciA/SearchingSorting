const jobs = [
  { skill: "Linear search", title: "The missing badge", oneD: true,
    story: "Find where a badge number first appears in the drawer. Report -1 if it is not there.",
    signature: "int findBadge(int[] badges, int badge)",
    note: "When can you stop early? And when is it too early to say it is missing?" },
  { skill: "Searching Strings", title: "Name the suspect", oneD: true,
    story: "Find where a name first appears on the suspect list, or report -1.",
    signature: "int findSuspect(String[] names, String name)",
    note: "Two Strings with the same letters can be different objects. Which comparison checks the letters?" },
  { skill: "Counting comparisons", title: "Every clue counts", oneD: true,
    story: "Search the clues from the front and report how many you had to check. A missing clue means checking them all.",
    signature: "int cluesChecked(ArrayList<String> clues, String target)",
    note: "ArrayList uses size() and get(i). The number checked and the index are not quite the same." },
  { skill: "2D linear search", title: "Wall of lockers",
    story: "Find the first locker holding the key, going row by row. Report {row, col}, or {-1, -1}.",
    signature: "int[] findKey(int[][] lockers, int key)",
    note: "Returning from inside both loops ends the whole search at once." },
  { skill: "2D String search", title: "The evidence board",
    story: "Is this place pinned anywhere on the board?",
    signature: "boolean onTheBoard(String[][] board, String word)",
    note: "Only return false after every spot has been checked." },
  { skill: "Binary search", title: "The sorted cabinet", oneD: true,
    story: "Case files are sorted by number. Find one by cutting the search area in half each time.",
    signature: "int findFile(int[] files, int id)",
    note: "Keep a low and a high index. After checking the middle, which half can you throw away?" },
  { skill: "Binary search with compareTo", title: "Alias archive", oneD: true,
    story: "Aliases are filed alphabetically. Use binary search to find one.",
    signature: "int findAlias(String[] names, String name)",
    note: "compareTo gives a negative number, zero or a positive number. Work out what each one tells you." },
  { skill: "Runtime", title: "Race the clock", oneD: true,
    story: "Binary search the dictionary with mid = (low + high) / 2, and report how many words you checked.",
    signature: "int wordsChecked(ArrayList<String> words, String target)",
    note: "Count once each time you look at a middle word, including the one that matches." },
];

const $ = id => document.getElementById(id);
let current = 0;
let cleared = new Set();
const results = []; // latest test results for each job
try {
  cleared = new Set(JSON.parse(localStorage.getItem("case-files") || "[]"));
} catch (e) { /* progress just is not saved */ }

function show(i) {
  current = i;
  const job = jobs[i];
  $("skill").textContent = job.skill;
  $("title").textContent = `Case ${i + 1}: ${job.title}`;
  for (const key of ["story", "signature", "note"]) $(key).textContent = job[key];
  $("notes").open = false;
  $("prev").disabled = i === 0;
  $("next").disabled = i === jobs.length - 1;
  drawNav();
  drawResults();
}

function drawNav() {
  $("jobs").replaceChildren(...jobs.map((job, i) => {
    const b = document.createElement("button");
    b.textContent = `${cleared.has(i) ? "✓" : i + 1}  ${job.title}`;
    b.className = `${cleared.has(i) ? "done" : ""} ${i === current ? "current" : ""}`;
    b.onclick = () => show(i);
    return b;
  }));
  $("count").textContent = `${cleared.size} of ${jobs.length} cases closed`;
}

function drawGrid(grid, marks) {
  const table = document.createElement("table");
  const head = table.insertRow();
  for (let c = -1; c < grid[0].length; c++) {
    head.appendChild(document.createElement("th")).textContent = c < 0 ? "" : jobs[current].oneD ? c : `col ${c}`;
  }
  grid.forEach((row, r) => {
    const tr = table.insertRow();
    tr.appendChild(document.createElement("th")).textContent = jobs[current].oneD ? "index" : `row ${r}`;
    row.forEach((value, c) => {
      const td = tr.insertCell();
      td.textContent = value;
      if (marks.some(m => m[0] === r && m[1] === c)) td.className = "mark";
    });
  });
  $("grid").replaceChildren(table);
}

function drawResults() {
  const data = results[current];
  $("cases").replaceChildren();
  $("grid").replaceChildren();
  $("caption").textContent = "";
  $("console").hidden = !data?.console;
  $("console").textContent = data?.console || "";
  if (!data) {
    $("message").className = "";
    $("message").textContent = "Edit Levels.java, save it, then investigate.";
    return;
  }
  const passed = data.cases.filter(c => c.pass).length;
  $("message").className = data.pass ? "pass" : "fail";
  $("message").textContent = data.error || `${passed} of ${data.cases.length} tests passed` +
    (data.pass ? ". Case closed!" : ". Select a red test to inspect it.");
  const buttons = data.cases.map(c => {
    const b = document.createElement("button");
    b.textContent = `${c.pass ? "✓" : "✗"} ${c.name}`;
    b.className = c.pass ? "" : "bad";
    b.onclick = () => {
      buttons.forEach(other => other.classList.toggle("open", other === b));
      drawGrid(c.grid, c.marks);
      $("caption").textContent = c.detail;
    };
    return b;
  });
  $("cases").replaceChildren(...buttons);
  const firstBad = data.cases.findIndex(c => !c.pass);
  buttons[Math.max(0, firstBad)]?.click();
}

$("prev").onclick = () => show(current - 1);
$("next").onclick = () => show(current + 1);

$("run").onclick = async () => {
  const job = current;
  $("run").disabled = true;
  $("message").className = "";
  $("message").textContent = "Investigating...";
  let data;
  try {
    data = await (await fetch(`/run?level=${job + 1}`, { method: "POST" })).json();
  } catch (e) {
    data = { pass: false, error: "Cannot reach the server. Is Runner still running?", cases: [] };
  }
  results[job] = data;
  data.pass ? cleared.add(job) : cleared.delete(job);
  try { localStorage.setItem("case-files", JSON.stringify([...cleared])); } catch (e) { /* ignore */ }
  $("run").disabled = false;
  drawNav();
  if (job === current) drawResults();
};

show(0);
