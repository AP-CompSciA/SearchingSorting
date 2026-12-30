const dives = [
  { skill: "Base case", title: "First descent",
    story: "Add up every whole number from 1 to n without a loop. Let a smaller dive do most of the adding.",
    signature: "int sumTo(int n)",
    note: "Which n is so easy you can answer at once? If someone gave you the answer for n - 1, what is left to do?" },
  { skill: "Shrinking a number", title: "Coral codes",
    story: "Each coral tag is a number. Report the sum of its digits.",
    signature: "int sumDigits(int n)",
    note: "n % 10 and n / 10 split a number into two pieces. Which piece is smaller and still a problem?" },
  { skill: "Recursion on Strings", title: "Echo chamber",
    story: "The cave sends every message back reversed. Do the same.",
    signature: "String reverse(String s)",
    note: "Take one letter off with substring. Where should that letter go after the rest is reversed?" },
  { skill: "Recursion on arrays", title: "Pressure log",
    story: "Total the readings from a given index to the bottom of the log.",
    signature: "int sumFrom(int[] readings, int index)",
    note: "The array never gets shorter. What changes from one call to the next, and when is nothing left?" },
  { skill: "Two base cases", title: "Mirror fish",
    story: "A mirror fish has a name that reads the same both ways. Is this one?",
    signature: "boolean isPalindrome(String s)",
    note: "Compare the two ends with equals. One result settles it at once; the other means look further in." },
  { skill: "Recursive binary search", title: "The trench",
    story: "Find a depth in a sorted chart by searching only the half that could hold it.",
    signature: "int binarySearch(int[] depths, int target, int low, int high)",
    note: "What do low and high look like when there is nowhere left to search? Remember to return what the next call finds." },
  { skill: "Merging", title: "Where currents meet",
    story: "Two sorted stretches sit side by side. Combine them into one sorted stretch.",
    signature: "void merge(int[] data, int low, int mid, int high)",
    note: "Build the result in a new array, then copy it back. Keep one index for each half, and watch for a half running out." },
  { skill: "Merge sort", title: "The abyss",
    story: "Sort the whole range: sort each half, then merge them.",
    signature: "void mergeSort(int[] data, int low, int high)",
    note: "How long is a range that needs no work? Trust each recursive call to sort its half." },
];

const $ = id => document.getElementById(id);
let current = 0;
let cleared = new Set();
const results = []; // latest test results for each dive
try {
  cleared = new Set(JSON.parse(localStorage.getItem("deep-dive") || "[]"));
} catch (e) { /* progress just is not saved */ }

function show(i) {
  current = i;
  const dive = dives[i];
  $("skill").textContent = `${(i + 1) * 100} m · ${dive.skill}`;
  $("title").textContent = `Dive ${i + 1}: ${dive.title}`;
  for (const key of ["story", "signature", "note"]) $(key).textContent = dive[key];
  $("notes").open = false;
  $("prev").disabled = i === 0;
  $("next").disabled = i === dives.length - 1;
  document.body.style.setProperty("--depth", i);
  drawNav();
  drawResults();
}

function drawNav() {
  $("dives").replaceChildren(...dives.map((dive, i) => {
    const b = document.createElement("button");
    b.textContent = `${cleared.has(i) ? "✓" : i + 1}  ${dive.title}`;
    b.className = `${cleared.has(i) ? "done" : ""} ${i === current ? "current" : ""}`;
    b.onclick = () => show(i);
    return b;
  }));
  $("count").textContent = `${cleared.size} of ${dives.length} dives complete`;
}

function drawResults() {
  const data = results[current];
  $("log").replaceChildren();
  $("console").hidden = !data?.console;
  $("console").textContent = data?.console || "";
  if (!data) {
    $("message").className = "";
    $("message").textContent = "Edit Levels.java, save it, then dive.";
    return;
  }
  const passed = data.cases.filter(c => c.pass).length;
  $("message").className = data.pass ? "pass" : "fail";
  $("message").textContent = data.error || `${passed} of ${data.cases.length} checks passed` +
    (data.pass ? ". Dive complete!" : ".");
  // Failures go first so they are seen without scrolling.
  const sorted = [...data.cases].sort((a, b) => a.pass - b.pass);
  $("log").replaceChildren(...sorted.map(c => {
    const li = document.createElement("li");
    li.className = c.pass ? "ok" : "bad";
    li.appendChild(document.createElement("code")).textContent = `${c.pass ? "✓" : "✗"} ${c.call}`;
    if (!c.pass) li.appendChild(document.createElement("span")).textContent = c.detail;
    return li;
  }));
}

$("prev").onclick = () => show(current - 1);
$("next").onclick = () => show(current + 1);

$("run").onclick = async () => {
  const dive = current;
  $("run").disabled = true;
  $("message").className = "";
  $("message").textContent = "Diving...";
  let data;
  try {
    data = await (await fetch(`/run?level=${dive + 1}`, { method: "POST" })).json();
  } catch (e) {
    data = { pass: false, error: "Cannot reach the server. Is Runner still running?", cases: [] };
  }
  results[dive] = data;
  data.pass ? cleared.add(dive) : cleared.delete(dive);
  try { localStorage.setItem("deep-dive", JSON.stringify([...cleared])); } catch (e) { /* ignore */ }
  $("run").disabled = false;
  drawNav();
  if (dive === current) drawResults();
};

show(0);
