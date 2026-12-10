# U&M (UandM) - FSKTM Student Helper

WIX1002 group assignment + FOP Hackathon 2026 - Track: Campus Life & Student Service - SDG 4 (Quality Education) - Group188:GTA6

A Java Swing app that helps FSKTM students organise campus information in one place:
a calendar (classes, assignment deadlines, exams, campus events), a Student Pass renewal guide,
the official FSKTM handbooks, a bilingual campus map with walking routes, and an AI assistant.

## 1. Setup (NetBeans)
1. File > New Project > Java with Ant > Java Application. Untick "Create Main Class". Finish.
2. Copy every file in `src/` into the project's `src` folder (default package).
3. Copy the `data` folder into the **project folder** (same level as `src` and `build.xml`).
4. Copy `config.example.txt` into the project folder and rename the copy to `config.txt` (see section 2).
   Put your API key in `config.txt` (listed in `.gitignore`, so it is not uploaded to GitHub),
   or keep it out of the project entirely in your private key file
   `C:\Users\<you>\.umcampuscompass\api_key.txt` (one line: just the key).
5. Right-click `Main.java` > Run File. Choose **Graphical App** or **Text Menu (console)**.
6. If the map or the lists are empty, the `data` folder is in the wrong place (step 3).

Demo accounts: `student` / `student123` and `admin` / `admin123`. New students can register.

## 2. AI setup (for the evaluator)
The AI Assistant calls a real AI service. The key is **never stored in readable form in the project**.
At runtime `AIHelper` looks for it in this order:
1. the environment variable `UM_AI_API_KEY`;
2. your private key file `C:\Users\<you>\.umcampuscompass\api_key.txt` (one line: just the key,
   protected so only your Windows account can read it);
3. `config.txt` (the evaluator can simply put the key there; it is listed in `.gitignore`,
   so it is not uploaded to GitHub).

`config.txt` is listed in `.gitignore`, so it is not uploaded to GitHub.

```
API_URL=<chat-completions address of your AI provider>
API_KEY=PUT_YOUR_API_KEY_HERE      (the real key lives here, in the env variable, or in the private key file)
MODEL=<model name>
```
The request uses the common OpenAI-compatible "chat completions" format. `config.example.txt` shows
examples (the provider from the hackathon guide, Google Gemini, OpenAI). Tested with Google Gemini
(`MODEL=gemini-3.5-flash-lite`). If the AI page shows "error 404 ... model", change `MODEL` to a model
name listed in your provider's console.
Without a key or internet, `AIHelper` throws `AIServiceException`; the app shows an offline answer
built from its own data and every other feature keeps working.

## 3. Features by role
| Feature | Student | Admin |
|---|---|---|
| Login / Register | log in, register | log in |
| Home | today's classes, Next Class card with map route, coming deadlines, Student Pass status | overview counts |
| Calendar | add classes (clash check), assignments, exams; mark done; register for events (capacity check); show room on map; export report; "AI: Plan My Week" | post / delete events, see who registered, export |
| Visa Guide | set expiry date (warning under 90 days), tick renewal checklist, progress bar, export checklist, ask AI | add / edit / delete / reorder steps |
| Handbook | read introduction, open page, download PDF, copy link, ask AI | add / edit / delete handbooks |
| Campus Map | bilingual search (English / Malay), typo suggestion, route on OpenStreetMap map, numbered directions, recent and saved rooms | add / edit / delete rooms and places, drag buildings |
| AI Assistant | chat with quick questions; answers use the user's own data | same |

## 4. How the requirements are met
| Requirement | Where |
|---|---|
| Week 1-10 topics | variables, if/switch, loops, methods, arrays, Strings, file I/O, classes everywhere; `ConsoleApp` shows them in a Scanner menu |
| At least 10 classes | 41 classes (section 7) |
| Text menu with Scanner | `ConsoleApp` (choose "Text Menu" at start) |
| Plain arrays + counters, no collections | e.g. `User[] users` + `userCount`, `CalendarItem[] items` + `itemCount`, `Room[]`, `Building[]`, `VisaStep[]`, `HandbookEntry[]`, parallel `String[]` arrays for registrations and visa progress; search / add / delete with loops |
| Text files, reload on restart | section 5 |
| Reports saved to file | `reports/calendar_*.txt`, `reports/visa_*.txt`, `reports/room_directory_*.txt` |
| AIHelper + `String ask(String prompt)` | `AIHelper` (only class that calls the AI) |
| HttpURLConnection, JSON with String methods | `AIHelper.ask`, `escapeJson`, `extractString` (indexOf / substring / charAt) |
| Key from config.txt | `AIHelper.loadConfig` |
| AIServiceException fallback | thrown by `AIHelper`, caught in `CampusAssistant.ask` |
| AI log | every reply shown is appended to `data/ai_log.txt` |
| Abstract class + 2 subclasses, overriding | `User` -> `Student`, `Admin`; `CalendarItem` -> `ClassSession`, `Assignment`, `Exam`, `CampusEvent` (`getType`, `getNextDate`, `getWhenText`, `getReminder`, `toFileLine`) |
| Custom exceptions | `InvalidInputException`, `LoginFailedException`, `AIServiceException` |
| Invalid input does not crash | every form / menu validates and shows a message |

## 5. Data files (all in `data/`, `|` separated, lines starting with # are comments)
| File | Line format |
|---|---|
| users.txt | `ROLE\|username\|password\|fullName\|extra` (ROLE = STUDENT or ADMIN; extra = programme or office). The password column stores a one-way PBKDF2 hash (`PBKDF2$...`), never the real password; a plain-text line (e.g. a manually added Admin) is hashed automatically at the next start-up. |
| calendar.txt | `CLASS\|id\|owner\|title\|location\|start\|end\|DAY\|course`<br>`ASSIGN\|id\|owner\|title\|location\|time\|dueDate\|course\|done`<br>`EXAM\|id\|owner\|title\|location\|time\|date\|course`<br>`EVENT\|id\|ALL\|title\|location\|time\|date\|organizer\|capacity` |
| registrations.txt | `eventId\|username` |
| visa_steps.txt | `id\|order\|title\|description` |
| visa_progress.txt | `username\|stepId` |
| visa_expiry.txt | `username\|yyyy-mm-dd` |
| handbook.txt | `session\|title\|link\|downloadLink\|description` |
| buildings.txt | `code\|nameEN\|nameMS\|type\|onMap\|x\|y\|width\|height` |
| rooms.txt | `id\|nameEN\|nameMS\|alias1;alias2\|building\|level\|access\|step1;step2` |
| paths.txt | `NODE\|id\|x\|y` and `EDGE\|idA\|idB` (walkways for shortest-route search) |
| terms.txt | `malayWord\|englishWord` |
| recent_<user>.txt, favourites_<user>.txt | one room id per line |
| ai_log.txt | `time\|username\|AI or OFFLINE\|question\|answer` (new lines stored as \n) |
| campus_map.png | OpenStreetMap picture of the FSKTM area |

## 6. Data sources (check on site before the demo)
- FSKTM room codes and names: fsktm.um.edu.my/development. Room locations: FSKTM Freshmen Guidebook floor plans (2020/21).
- Map: (c) OpenStreetMap contributors (ODbL). Buildings and walkways traced by hand, so routes are estimates.
- Handbooks: fsktm.um.edu.my/student-handbook.
- Visa steps: UM Student Pass and Visa Unit forms (renewal 3 months before expiry, fee to EMGS by JomPAY, Etiqa insurance) and EMGS (renewals go through the institution). Rules change - always confirm with visa@um.edu.my.
- Timetable, deadlines, exams and events in calendar.txt are SAMPLE data for the demo account.

## 7. Classes (41)
- **Start / shared:** Main, AppData, ConsoleApp, UITheme
- **Users:** User (abstract), Student, Admin, UserManager, LoginPanel, PasswordHash
- **AI:** AIHelper, CampusAssistant
- **Screens:** MainFrame, HomePanel, CalendarPanel, VisaPanel, HandbookPanel, AIPanel
- **Calendar:** CalendarItem (abstract), ClassSession, Assignment, Exam, CampusEvent, CalendarManager
- **Visa:** VisaStep, VisaManager
- **Handbook:** HandbookEntry, HandbookManager, HandbookDialog
- **Map:** Building, Room, TermDictionary, RouteFinder, RoomManager, SavedPlaces, MapPanel, RoomFinderPanel, ReportGenerator
- **AI:** AIHelper, CampusAssistant
- **Exceptions:** InvalidInputException, LoginFailedException, AIServiceException

## 8. Module guide (code walkthrough)
| Module | Key classes | Methods to show | What to demo (incl. invalid input) |
|---|---|---|---|
| Login, Home, Text menu | User, Student, Admin, UserManager, LoginPanel, MainFrame, ConsoleApp | `UserManager.login()`, `registerStudent()`, `MainFrame.loginAs()` / `showPage()` | wrong password -> LoginFailedException message; register with a space in the username -> InvalidInputException; text menu: type `abc` at "Choose:" |
| Calendar | CalendarItem + ClassSession, Assignment, Exam, CampusEvent, CalendarManager, CalendarPanel | `getReminder()` overridden in each subclass; `CalendarManager.addClass()` (clash check), `toggleRegistration()`, `getItemsFor()` (bubble sort) | add a class that clashes; date `2026-13-40`; time `25:00`; register for a full event; student tries to delete an event |
| Visa Guide | VisaStep, VisaManager, VisaPanel | `daysLeft()`, `statusText()`, `toggleStep()`, `moveStep()` | set expiry date `abc`; tick steps; Admin adds / moves a step |
| Handbook | HandbookEntry, HandbookManager, HandbookPanel | `sortNewestFirst()`, `validate()`, `open()` / `download()` | Admin adds session `2027` (wrong format) or link `ftp://...` |
| Campus Map | Room, Building, TermDictionary, RoomManager, RouteFinder, MapPanel, RoomFinderPanel | `RoomManager.search()` (Malay -> English words), `suggest()` + `editDistance()`, `RouteFinder.findRoute()` (Dijkstra) | search `dewan kuliah 1`, `makmal mikro 3`, typo `perpustakan`; Admin adds a room with an existing ID |
| AI Assistant | AIHelper, CampusAssistant, AIPanel, AIServiceException | `AIHelper.ask()` (HttpURLConnection), `escapeJson()`, `extractString()`; `CampusAssistant.ask()` (catch + offline answer + `ai_log.txt`) | real answer; then change one letter of the key in config.txt, restart -> AIServiceException caught, offline answer shown |
| Files and reports | all managers, ReportGenerator | every `load...()` / `save...()` method | export reports; close and reopen the app -> data is still there |

