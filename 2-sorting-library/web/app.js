const jobs = [
  { skill: "Swapping", title: "Trade places",
    story: "Two books are in each other's spots. Trade them without losing either one.",
    signature: "void swap(int[] shelf, int i, int j)",
    note: "What happens to the old value the moment you write over a spot?" },
  { skill: "Finding a minimum", title: "Find the thinnest",
    story: "Look from index start to the end and report where the smallest value is. Report the first one if there is a tie.",
    signature: "int indexOfSmallest(int[] shelf, int start)",
    note: "You need to remember a position, not just a value. Which position should you assume is best before you look?" },
  { skill: "Selection sort: one step", title: "First in line",
    story: "Put the right book at index i: trade it with the smallest one from i to the end.",
    signature: "void selectionStep(int[] shelf, int i)",
    note: "You have already written two tools that help. Finish looking before you move anything." },
  { skill: "Selection sort", title: "Shelve the row",
    story: "Sort the whole shelf by filling one spot at a time, starting from the left.",
    signature: "void selectionSort(int[] shelf)",
    note: "Which spots need a step? Once all but one are right, what about the last one?" },
  { skill: "Insertion sort: one step", title: "Slide it in",
    story: "The books left of index i are in order. Slide the book at i into its place among them.",
    signature: "void insertStep(int[] shelf, int i)",
    note: "Hold the book in a variable first. Shift only while there is a spot to the left and its book is larger." },
  { skill: "Insertion sort", title: "The returns cart",
    story: "Sort the whole shelf by growing a sorted section on the left, one book at a time.",
    signature: "void insertionSort(int[] shelf)",
    note: "Is a section with one book already sorted? Make sure the very last book gets its turn." },
  { skill: "Runtime", title: "Count the work",
    story: "The head librarian wants to know how hard you worked. Insertion sort the shelf and report how many times a book shifted right.",
    signature: "int countShifts(int[] shelf)",
    note: "Count where a value actually moves. Putting the held book down is not a shift." },
  { skill: "Sorting objects", title: "Sort the books",
    story: "Order the books from fewest pages to most. Books with equal pages keep their original order.",
    signature: "void sortByPages(ArrayList<Book> books)",
    note: "Hold a whole Book, compare page counts, and use get and set. When pages are equal, should anything move?" },
];

const $ = id => document.getElementById(id);
let current = 0;
let cleared = new Set();
const results = []; // latest test results for each job
try {
  cleared = new Set(JSON.parse(localStorage.getItem("sorting-library") || "[]"));
} catch (e) { /* progress just is not saved */ }

function show(i) {
  current = i;
  const job = jobs[i];
  $("skill").textContent = job.skill;
  $("title").textContent = `Task ${i + 1}: ${job.title}`;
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
  $("count").textContent = `${cleared.size} of ${jobs.length} shelves sorted`;
}

function drawGrid(grid, rows, marks) {
  const table = document.createElement("table");
  const head = table.insertRow();
  head.appendChild(document.createElement("th")).textContent = "index";
  for (let c = 0; c < Math.max(...grid.map(row => row.length)); c++) {
    head.appendChild(document.createElement("th")).textContent = c;
  }
  grid.forEach((row, r) => {
    const tr = table.insertRow();
    tr.appendChild(document.createElement("th")).textContent = rows[r];
    row.forEach((value, c) => {
      const td = tr.insertCell();
      td.textContent = value;
      if (marks.includes(c)) td.className = "mark";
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
    $("message").textContent = "Edit Levels.java, save it, then check the shelf.";
    return;
  }
  const passed = data.cases.filter(c => c.pass).length;
  $("message").className = data.pass ? "pass" : "fail";
  $("message").textContent = data.error || `${passed} of ${data.cases.length} tests passed` +
    (data.pass ? ". Shelf sorted!" : ". Select a red test to inspect it.");
  const buttons = data.cases.map(c => {
    const b = document.createElement("button");
    b.textContent = `${c.pass ? "✓" : "✗"} ${c.name}`;
    b.className = c.pass ? "" : "bad";
    b.onclick = () => {
      buttons.forEach(other => other.classList.toggle("open", other === b));
      drawGrid(c.grid, c.rows, c.marks);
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
  $("message").textContent = "Checking...";
  let data;
  try {
    data = await (await fetch(`/run?level=${job + 1}`, { method: "POST" })).json();
  } catch (e) {
    data = { pass: false, error: "Cannot reach the server. Is Runner still running?", cases: [] };
  }
  results[job] = data;
  data.pass ? cleared.add(job) : cleared.delete(job);
  try { localStorage.setItem("sorting-library", JSON.stringify([...cleared])); } catch (e) { /* ignore */ }
  $("run").disabled = false;
  drawNav();
  if (job === current) drawResults();
};

show(0);
