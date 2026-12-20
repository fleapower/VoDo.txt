# VoDo.txt (ˈvü-ˌdü ˈdät ˈtekst)

VoDo.txt is a todo.txt based to do list. I initially hoped to update _Simpletask_, but it proved daunting. With the exception of [recurrence](https://github.com/fleapower/vodotxt?tab=readme-ov-file#the-vodo-extensions-recurrence--last), VoDo.txt uses the standard [todo.txt](https://github.com/todotxt/todo.txt/blob/master/README.md#todotxt-format-rules) format with a focus on speed.

---

## Quick Start: Initial Setup
When you first launch VoDo.txt, you'll be given a **Welcome Setup** screen. Click the button to choose a location on your device. VoDo.txt will automatically create a `vodo.txt` subfolder and initialize your `todo.txt` and `done.txt` (archive) files. If you do not want to use these files, you can specifically select which files you would like to use in the "Files" section of settings.

---

## Cloud Sync (Nextcloud & Google Drive)

Select your preferred cloud service in **Settings** under the **Sync Provider** dropdown (**None**, **Nextcloud (WebDAV)**, or **Google Drive**).

### Nextcloud (WebDAV) Sync
- **Setup**: Select **Nextcloud (WebDAV)**, then enter your Server URL (e.g. `https://your-nextcloud.com`), Username, and App Password.
- **Security**: For maximum security, use a dedicated App Password generated under *Nextcloud Settings -> Security -> Devices & sessions*. VoDo.txt automatically enforces HTTPS for all WebDAV traffic and encrypts credentials on your device using Android Keystore encryption (`EncryptedSharedPreferences`).
- **Directory Setup**: Create a directory (such as `VoDotxt`) on your Nextcloud server first, then include that folder in your Server URL (e.g. `https://your-nextcloud.com/remote.php/dav/files/username/VoDotxt/`). VoDo.txt will sync your `todo.txt` and `done.txt` files inside that directory.

### Google Drive Sync
- **Setup**: Select **Google Drive** as your Sync Provider and choose your Google account.
- **Folder Location**: A `vodo.txt` folder is created in the root of your Google Drive (or you can specify a custom folder).
- **Restricted Access**: Uses Google's restricted `DRIVE_FILE` scope—VoDo.txt can only access files and folders created or opened by the app itself.

### Sync Features & Conflict Resolution
- **Instant Reconnect Sync**: The moment internet connectivity is restored (e.g., turning off Airplane Mode or reconnecting to Wi-Fi/Cellular), VoDo.txt automatically detects the network and syncs immediately.
- **Conflict Resolution & Safety Backups**: When setting up a sync service, switching providers, or if a task is edited on your phone and cloud simultaneously, VoDo.txt prompts you to select **Use Cloud Version** or **Use Local Version**. A timestamped backup copy (e.g. `todo_20261217_120000.txt`) is automatically saved in your **Conflicts Folder** so no data is ever lost.
- **Manual Refresh**: Swipe down on the task list at any time to force an instant sync.

> **Note**: If you have a pre-existing `todo.txt` file, you can copy it to your Android device, upload it to your cloud folder, or let VoDo.txt prompt you to choose which version to keep upon initial sync.

---

## Managing Tasks

### Adding a Task
Tap the **[+]** button. The **Task Details** dialog will open:
- **Auto-Population**: If you have active filters, the task field is automatically prepopulated with priority, date, and tags.
- **Smart Formatting**: You can type directly in the task field or use the buttons to add tags.
- **Creation Date**: If enabled in Settings, the current date is added automatically.
- **Dynamic Priorities, Contexts, and Projects**: The only priorities, contexts, and tags available in the pull down menus will be those currently in use. If you would like to create additional priorities, contexts, or projects, you will need to manually type them in the task field.

#### Natural Language Parsing
When entering or editing a task, you can use natural language to set due dates. Type `due:` followed by a keyword, and it will fill in the correctly formatted date:
- `due:today` -> `due:2026-09-08`
- `due:tomorrow` -> `due:2026-09-09`
- `due:monday` (or any day of the week) -> Snaps to the **next** occurrence of that day.

> **Note**: This is a quick-entry feature. The actual file always stores dates in the standard `YYYY-MM-DD` format for compatibility.

### Editing a Task
Simply tap any task in the list to open the Details dialog. You can edit the raw text or use the quick-action icons for Priority, Due Date, Recurrence, Context, and Projects.

### Toggling Task Completion
There are four ways to toggle task completion:
- **Doubletap**: Configurable in Settings.
- **Checkbox**: Can be hidden in Settings.
- **Swipe Right**: Configurable in Settings. You can choose to postpone by one day, complete, or do nothing with a right swipe.
- **Select**: Long press and then tap the checkmark in the bottom menu.

> **Note**: Completed tasks remain in your `todo.txt` list until you tap **Archive Completed Tasks** in **Settings**, which safely moves them into your `done.txt` archive file.

### Quick Add Shortcut
Long-press the **VoDo.txt app icon** on your home screen. You can launch a minimalist "Quick Add" popup or place the shortcut directly onto your home screen for one-tap entry.

### Searching
The magnifying glass in the top right allows you to search the current filter set. If you want to search all tasks, you need to clear the filter first.

### Quick Action
Automatically provides shortcuts for **Links**, **Emails**, and **Phone Numbers** found in your tasks.

---

## Interaction & Gestures

<!-- ![Main Menu Legend](VoDotxt_main_legend.jpg) -->
<img src="docs/vodotxt/VoDotxt_main_legend.jpg" alt="Selection Menu Legend" style="max-width: 500px; width: 100%;">

### Main Menu Button Legend (Left to Right)
1. **Settings**: Configure app behavior, themes, and file locations.
2. **Status Filter**: Cycle through showing All tasks, Incomplete only, or Completed only.
3. **Date Filter**: Cycle through All tasks, Today's tasks, or Tomorrow's tasks.
4. **Priority Filter**: Cycle through filtering by specific priorities or clear the filter.
5. **Sort**: Cycle the list order between File Order, Due Date, or Priority.
6. **Add Task**: Add task in Task Details dialog.

---

<!--![Selection Menu Legend](VoDtxt_select_legend.jpg)-->
<img src="docs/vodotxt/VoDtxt_select_legend.jpg" alt="Selection Menu Legend" style="max-width: 500px; width: 100%;">

### Selection Mode Button Legend (Left to Right)
*Selection mode is entered by long-pressing a task.*
1. **Settings**: Configure app behavior, themes, and file locations.
2. **Bulk Delete**: Permanently delete all selected tasks.
3. **Select All**: Select all tasks currently visible in the list.
4. **Bulk Priority**: Assign or clear the priority for all selected tasks.
5. **Bulk Change Date**: Set or clear the due date for all selected tasks.
6. **Bulk Contexts/Projects**: Add or remove tags across all selected tasks.
7. **Bulk Toggle Complete**: Mark all selected tasks as complete (or incomplete).

---

- **Swipe Right**: Quickly complete or postpone a task (configurable in Settings).
- **Swipe Left**: Open the **Filter Drawer**.
- **Drag and Drop**: In **File Sort** mode, long-press and hold, then drag to physically reorder your tasks.

---

## Filtering
The **Filter Drawer** (swipe left).

- **Ad-hoc Filtering**: Tap any Context (@) or Project (+) to instantly filter your list.
- **Inversion**: Tap the "Invert" checkbox to see everything *except* the selected tags (e.g., "Show me everything that isn't @work").
- **Saving Filters**: Create filter combinations and save them with a name.
- **Priority List**: Displays your active priorities with horizontal scrolling support.
- **Draft Logic**: When you click "Create New Filter," the dialog is prepopulated with whatever filters you currently have active.
- **Instant Clearing**: Tap the active filter title bar at the top of the main screen or select **All Tasks** in the Filter Drawer to instantly clear all active filters.
- **Reordering**: Use the handles to reorder saved filters.
- **Deleting**: Long-press a filter name to delete it.

---

## Recurrence & Last
While VoDo.txt follows the `todo.txt` standard, it adds two tags to handle repeating tasks.

### 1. Recurrence (`r:`)
The rule for recurrence is simple: **Where is the letter?**

| Syntax | Meaning | Usable Letters | Example | Read as... |
| :--- | :--- | :--- | :--- | :--- |
| **Letter First** | On a specific day | W, M | `r:w02` | "Weekly on the 2nd day (Monday)" |
| **Letter Last** | Every X units | D, W, M, Y | `r:03w` | "Recur every 3 weeks" |
| **Annual** | Every year | Y | `r:y0304` | "Every March 4th" |

> **Formatting**: In the recurrence string, the numeric part is always **two digits** (e.g., `01`, `03`, `15`), except when performing a yearly recurrence on a specific date (`Annual`), which requires **four digits** (MMDD format).

> NOTE: Recurrence days do not shift. If you have `r:w02` (Monday) and postpone the task to Tuesday, the *next* occurrence will still correctly fall on a Monday.

### 2. The Last Tag (`last:`)
Whenever a recurring task is completed, VoDo.txt automatically adds a `last:YYYY-MM-DD` tag. This keeps a record of exactly when you last performed that action. This can be disabled in Settings.
> NOTE: After disabling last tags in Settings, existing last tags will be removed as each individual recurring task is completed.

---

## Settings Reference
- **Appearance**: Customize font size, themes (Light/Dark/System), and toggle checkboxes.
- **Sync Options**: Choose your Cloud Sync Provider (**None**, **Nextcloud (WebDAV)**, or **Google Drive**).
- **Gestures**: Choose if a right-swipe completes or postpones a task.
- **Protocol Options**: Toggle "Auto-Creation Date" or choose to "Maintain Last Tag."
- **Archiving**: One-tap to move all completed tasks into your `done.txt` file.
- **Debugging & Security**: Toggle "Enable Debug Logging" to view real-time sync diagnostics (`View Logs`). All credentials and tokens are encrypted at rest using Android Keystore encryption (`EncryptedSharedPreferences`).
- **Backup/Restore**: Export your entire app configuration (including all saved filters and gesture settings) to a JSON file.

---

[GitHub Repository](https://github.com/fleapower/vodotxt)
