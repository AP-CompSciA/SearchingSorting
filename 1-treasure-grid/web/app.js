const levels = [
  { skill: "Declare and create", title: "Draw the map",
    story: "You washed ashore with blank parchment. Make a map with the requested number of rows and columns.",
    signature: "int[][] createMap(int rows, int cols)",
    note: "new makes the array and fills every int spot with 0. The first size is rows, the second is columns.",
    example: "int[][] seats = new int[2][3];   // 2 rows, 3 columns" },
  { skill: "Initializer lists", title: "Copy the old chart",
    story: "A torn chart shows the island. Recreate it exactly:\n4 7 1 6\n0 9 2 5\n8 3 1 4",
    signature: "int[][] starterIsland()",
    note: "An initializer list creates and fills an array at once. Each inner pair of braces is one row.",
    example: "int[][] scores = { {90, 85},\n                   {70, 100} };" },
  { skill: "Set a value", title: "Bury the treasure",
    story: "Hide your treasure (a 9) at one spot. Leave the rest of the map alone.",
    signature: "void placeTreasure(int[][] map, int row, int col)",
    note: "Assign to one spot with two indexes: row first, then column. Both start at 0.",
    example: "seats[1][2] = 5;   // second row, third column" },
  { skill: "Get a value", title: "Dig here",
    story: "Your compass points to a row and column. Report what is buried there.",
    signature: "int readSpot(int[][] map, int row, int col)",
    note: "Use the same two indexes to read a value.",
    example: "int ticket = seats[0][1];" },
  { skill: "Row and column length", title: "Survey the island",
    story: "Before rationing supplies, find how many spots the map has.",
    signature: "int countSpots(int[][] map)",
    note: "length has no parentheses. The array's length counts rows; one row's length counts columns.",
    example: "int rows = seats.length;\nint cols = seats[0].length;" },
  { skill: "Lengths as indexes", title: "The far corner",
    story: "Legend says to dig in the bottom right corner, whatever the size of the map.",
    signature: "int lastSpot(int[][] map)",
    note: "The largest valid index is one less than the length. Going past it throws ArrayIndexOutOfBoundsException.",
    example: "int[] nums = {4, 8, 15};\nint last = nums[nums.length - 1];" },
  { skill: "Get and set together", title: "Trick the pirates",
    story: "Swap the contents of two spots so the rival crew digs in the wrong place.",
    signature: "void swapSpots(int[][] map, int r1, int c1, int r2, int c2)",
    note: "Save one value in a variable before you overwrite it.",
    example: "int temp = a;\na = b;\nb = temp;" },
];

const $ = id => document.getElementById(id);
let current = 0;
let solved = new Set();
const results = []; // latest test results for each level
try {
  solved = new Set(JSON.parse(localStorage.getItem("solved-2d") || "[]"));
} catch (e) { /* progress just is not saved */ }

function show(i) {
  current = i;
  $("notes").open = false;
  const level = levels[i];
  $("skill").textContent = level.skill;
  $("title").textContent = `Level ${i + 1}: ${level.title}`;
  for (const key of ["story", "signature", "note", "example"]) $(key).textContent = level[key];
  $("story").style.whiteSpace = "pre-line";
  $("prev").disabled = i === 0;
  $("next").disabled = i === levels.length - 1;
  drawNav();
  drawResults();
}

function drawNav() {
  $("levels").replaceChildren(...levels.map((level, i) => {
    const b = document.createElement("button");
    b.textContent = solved.has(i) ? "✓" : i + 1;
    b.title = `Level ${i + 1}: ${level.title}`;
    b.setAttribute("aria-label", b.title);
    b.className = `${solved.has(i) ? "solved" : ""} ${i === current ? "current" : ""}`;
    b.onclick = () => show(i);
    return b;
  }));
  $("progress").style.width = `${(solved.size / levels.length) * 100}%`;
  $("count").textContent = `${solved.size} of ${levels.length} levels cleared`;
}

function drawGrid(grid, marks) {
  const table = document.createElement("table");
  const cols = Math.max(0, ...grid.map(r => r.length));
  if (grid.length) {
    const head = table.insertRow();
    for (let c = -1; c < cols; c++) {
      head.appendChild(document.createElement("th")).textContent = c < 0 ? "" : `col ${c}`;
    }
  }
  grid.forEach((row, r) => {
    const tr = table.insertRow();
    tr.appendChild(document.createElement("th")).textContent = `row ${r}`;
    row.forEach((value, c) => {
      const td = tr.insertCell();
      td.textContent = value;
      td.title = `map[${r}][${c}] = ${value}`;
      td.style.animationDelay = `${(r + c) * 0.05}s`;
      if (marks.some(m => m[0] === r && m[1] === c)) td.classList.add("mark");
      if (value === 9) td.classList.add("gem");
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
    $("message").textContent = "Edit Levels.java, save it, then run the tests.";
    return;
  }
  const passed = data.cases.filter(c => c.pass).length;
  $("message").className = data.pass ? "pass" : "fail";
  $("message").textContent = data.error || `${passed} of ${data.cases.length} tests passed` +
    (data.pass ? ". Level cleared!" : ". Click a red test to inspect it.");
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
  const level = current;
  $("run").disabled = true;
  $("message").className = "";
  $("message").textContent = "Compiling and testing...";
  let data;
  try {
    data = await (await fetch(`/run?level=${level + 1}`, { method: "POST" })).json();
  } catch (e) {
    data = { pass: false, error: "Cannot reach the server. Is Runner still running?", cases: [] };
  }
  results[level] = data;
  data.pass ? solved.add(level) : solved.delete(level);
  try { localStorage.setItem("solved-2d", JSON.stringify([...solved])); } catch (e) { /* ignore */ }
  $("run").disabled = false;
  drawNav();
  if (level === current) {
    drawResults();
  }
};

show(0);
