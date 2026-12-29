const jobs = [
  { skill: "Column total", title: "Count the baskets",
    story: "Each number is baskets picked. Total one column of the field.",
    signature: "int columnTotal(int[][] field, int col)",
    note: "One index stays the same while the other changes. Which one has to move to travel down a column?" },
  { skill: "Average", title: "Average yield",
    story: "The co-op wants the average of the whole field, decimals and all.",
    signature: "double averageYield(int[][] field)",
    note: "You need a total and a number of spots. Think about what Java does when you divide one int by another." },
  { skill: "Maximum", title: "Warmest spot",
    story: "Frost is coming. Find the largest temperature in the field, even if every reading is below zero.",
    signature: "int warmest(int[][] temps)",
    note: "Be careful what your best-so-far starts as. It should be a value that is really in the field." },
  { skill: "Subsection", title: "Survey one plot",
    story: "Count one kind of crop, but only inside the fenced plot. The fence rows and columns are included.",
    signature: "int countInPlot(int[][] field, int crop, int r1, int r2, int c1, int c2)",
    note: "Your loops do not have to start at 0 or stop at length." },
  { skill: "All have a property", title: "Ready to harvest?",
    story: "You may only harvest if every plant is at least 5 tall.",
    signature: "boolean allRipe(int[][] heights)",
    note: "One short plant settles the answer. When can you safely say true?" },
  { skill: "Consecutive pairs", title: "Twin sprouts",
    story: "Look for two equal values side by side in the same row.",
    signature: "boolean hasNeighborPair(int[][] field)",
    note: "If you look at the value one column to the right, where must the inner loop stop?" },
  { skill: "Duplicates", title: "Mixed-up tags",
    story: "Every animal tag should be different. Is any number used twice?",
    signature: "boolean hasDuplicate(int[][] tags)",
    note: "Compare each spot with the other spots. A spot always matches itself, so skip that comparison." },
  { skill: "Reverse", title: "Turn the tractor",
    story: "The tractor comes back the other way. Reverse the order of one row.",
    signature: "void reverseRow(int[][] field, int row)",
    note: "Swap from both ends toward the middle. What happens if you keep going past the middle?" },
  { skill: "Rotate", title: "Crop rotation",
    story: "Shift one row right by one. The last value wraps around to the front.",
    signature: "void rotateRowRight(int[][] field, int row)",
    note: "Save the value that would be lost. Then think about which end to start copying from." },
];

const $ = id => document.getElementById(id);
let current = 0;
let cleared = new Set();
const results = []; // latest test results for each job
try {
  cleared = new Set(JSON.parse(localStorage.getItem("harvest-grid") || "[]"));
} catch (e) { /* progress just is not saved */ }

function show(i) {
  current = i;
  const job = jobs[i];
  $("skill").textContent = job.skill;
  $("title").textContent = `Job ${i + 1}: ${job.title}`;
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
  $("count").textContent = `${cleared.size} of ${jobs.length} jobs done`;
}

function drawGrid(grid, marks) {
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
    $("message").textContent = "Edit Levels.java, save it, then check your work.";
    return;
  }
  const passed = data.cases.filter(c => c.pass).length;
  $("message").className = data.pass ? "pass" : "fail";
  $("message").textContent = data.error || `${passed} of ${data.cases.length} tests passed` +
    (data.pass ? ". Job done!" : ". Select a red test to inspect it.");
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
  $("message").textContent = "Compiling and testing...";
  let data;
  try {
    data = await (await fetch(`/run?level=${job + 1}`, { method: "POST" })).json();
  } catch (e) {
    data = { pass: false, error: "Cannot reach the server. Is Runner still running?", cases: [] };
  }
  results[job] = data;
  data.pass ? cleared.add(job) : cleared.delete(job);
  try { localStorage.setItem("harvest-grid", JSON.stringify([...cleared])); } catch (e) { /* ignore */ }
  $("run").disabled = false;
  drawNav();
  if (job === current) drawResults();
};

show(0);
