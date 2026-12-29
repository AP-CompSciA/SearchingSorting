const missions = [
  { skill: "Nested for loops", title: "Restore power",
    story: "A solar flare knocked out every panel. Switch them all back on by setting each one to 1.",
    signature: "void powerUp(int[][] panels)",
    note: "The outer loop picks a row. The inner loop visits every column in that row.",
    example: "for (int r = 0; r < seats.length; r++)\n{\n    for (int c = 0; c < seats[0].length; c++)\n    {\n        // use seats[r][c]\n    }\n}" },
  { skill: "Row-major order", title: "Incoming transmission",
    story: "Mission control sent a message as a grid of letters. Read it like a book: across each row, top row first.",
    signature: "String readRows(String[][] signal)",
    note: "Start with an empty String and add one letter at a time. In row-major order, rows are the outer loop.",
    example: "String word = \"\";\nword += letter;" },
  { skill: "Column-major order", title: "Sideways antenna",
    story: "The antenna got bumped. This message reads down each column, starting with the left column.",
    signature: "String readColumns(String[][] signal)",
    note: "Swap which loop is outside. The indexes still go [row][col].",
    example: "for (int c = 0; c < seats[0].length; c++)\n{\n    for (int r = 0; r < seats.length; r++)" },
  { skill: "Enhanced for loops", title: "Energy audit",
    story: "Life support needs to know the total energy stored in all the cells.",
    signature: "int totalEnergy(int[][] cells)",
    note: "In a 2D array, each row is a 1D array. The outer loop takes rows and the inner loop takes values.",
    example: "for (String[] row : names)\n{\n    for (String name : row)\n    {\n        System.out.println(name);\n    }\n}" },
  { skill: "Traverse and count", title: "Life sign scan",
    story: "Sensors report a code for every spot on the station. Count how many spots show the code you are given.",
    signature: "int countCode(int[][] scan, int code)",
    note: "Keep a counter outside both loops and add to it only when a value matches.",
    example: "int count = 0;\nif (score > 90)\n{\n    count++;\n}" },
  { skill: "Using the indexes", title: "Label the cargo bays",
    story: "Give each bay a label: 10 times its row, plus its column. Row 2, column 3 becomes 23.",
    signature: "void labelBays(int[][] bays)",
    note: "To change the array you need the indexes. Assigning to an enhanced for loop variable does not change the array.",
    example: "seats[r][c] = r + c;" },
  { skill: "2D arrays of objects", title: "Drone hangar",
    story: "Each spot holds a Drone object. Recharge every drone with a battery below 50. Numbers on screen are battery levels.",
    signature: "void rechargeLow(Drone[][] hangar)",
    note: "Open Drone.java to see its methods. An enhanced for loop can call a method that changes an object.",
    example: "for (Drone[] row : hangar)\n{\n    for (Drone d : row)" },
];

const $ = id => document.getElementById(id);
let current = 0;
let cleared = new Set();
const results = []; // latest test results for each mission
try {
  cleared = new Set(JSON.parse(localStorage.getItem("station-scan") || "[]"));
} catch (e) { /* progress just is not saved */ }

function show(i) {
  current = i;
  const mission = missions[i];
  $("skill").textContent = mission.skill;
  $("title").textContent = `Mission ${i + 1}: ${mission.title}`;
  for (const key of ["story", "signature", "note", "example"]) $(key).textContent = mission[key];
  $("notes").open = false;
  $("prev").disabled = i === 0;
  $("next").disabled = i === missions.length - 1;
  drawNav();
  drawResults();
}

function drawNav() {
  $("missions").replaceChildren(...missions.map((mission, i) => {
    const b = document.createElement("button");
    b.textContent = `${cleared.has(i) ? "✓" : i + 1}  ${mission.title}`;
    b.className = i === current ? "current" : "";
    b.onclick = () => show(i);
    return b;
  }));
  $("count").textContent = `${cleared.size} of ${missions.length} systems online`;
}

// Passed tests replay the mission's visiting order. It does not trace the student's loops.
function drawGrid(grid, passed) {
  const table = document.createElement("table");
  const head = table.insertRow();
  for (let c = -1; c < grid[0].length; c++) {
    head.appendChild(document.createElement("th")).textContent = c < 0 ? "" : `col ${c}`;
  }
  grid.forEach((row, r) => {
    const tr = table.insertRow();
    tr.appendChild(document.createElement("th")).textContent = `row ${r}`;
    row.forEach((value, c) => {
      const td = tr.insertCell();
      td.textContent = value;
      if (passed) {
        const step = current === 2 ? c * grid.length + r : r * row.length + c;
        td.className = "scan";
        td.style.animationDelay = `${step * 0.1}s`;
      }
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
    $("message").textContent = "Edit Levels.java, save it, then run diagnostics.";
    return;
  }
  const passed = data.cases.filter(c => c.pass).length;
  $("message").className = data.pass ? "pass" : "fail";
  $("message").textContent = data.error || `${passed} of ${data.cases.length} tests passed` +
    (data.pass ? ". System online." : ". Select a pink test to inspect it.");
  const buttons = data.cases.map(c => {
    const b = document.createElement("button");
    b.textContent = `${c.pass ? "✓" : "✗"} ${c.name}`;
    b.className = c.pass ? "" : "bad";
    b.onclick = () => {
      buttons.forEach(other => other.classList.toggle("open", other === b));
      drawGrid(c.grid, c.pass);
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
  const mission = current;
  $("run").disabled = true;
  $("message").className = "";
  $("message").textContent = "Compiling and testing...";
  let data;
  try {
    data = await (await fetch(`/run?level=${mission + 1}`, { method: "POST" })).json();
  } catch (e) {
    data = { pass: false, error: "Cannot reach the server. Is Runner still running?", cases: [] };
  }
  results[mission] = data;
  data.pass ? cleared.add(mission) : cleared.delete(mission);
  try { localStorage.setItem("station-scan", JSON.stringify([...cleared])); } catch (e) { /* ignore */ }
  $("run").disabled = false;
  drawNav();
  if (mission === current) drawResults();
};

show(0);
