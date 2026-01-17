# HardcoreRuns

A PaperMC plugin for Minecraft 1.21.x that creates challenging hardcore multiplayer runs with linked death mechanics.

## Features

- **Dynamic World Generation** - Creates linked Overworld, Nether, and End dimensions with synchronized seeds
- **Two Game Modes:**
  - **Linked Death Mode** - If any player dies, the entire run ends for all players
  - **Elimination Mode** - Individual players are eliminated on death; run continues until everyone is out
- **Victory Condition** - Defeat the Ender Dragon and enter the End Portal to win
- **Statistics Tracking** - Tracks wins and resets across server restarts
- **Live HUD** - Scoreboard showing stats and action bar timer showing run duration

## Commands

| Command | Permission | Description |
|---------|------------|-------------|
| `/hctoggle` | hardcoreruns.admin | Toggle between Linked Death and Elimination mode |
| `/hcui` | None | Toggle the scoreboard and timer display |
| `/hcreset` | hardcoreruns.admin | Reset win and reset counters to 0 |

## Requirements

- **Java Development Kit (JDK) 21** or higher
- **Apache Maven 3.6+**
- **PaperMC Server 1.21.x**

## Building from Source

### Step 1: Install Prerequisites

#### Install JDK 21

**Windows:**
1. Download JDK 21 from [Adoptium](https://adoptium.net/) or [Oracle](https://www.oracle.com/java/technologies/downloads/#java21)
2. Run the installer
3. Verify installation by opening a terminal and running:
   ```bash
   java -version
   ```
   You should see output indicating Java 21.

**macOS (using Homebrew):**
```bash
brew install openjdk@21
```

**Linux (Ubuntu/Debian):**
```bash
sudo apt update
sudo apt install openjdk-21-jdk
```

#### Install Apache Maven

**Windows:**
1. Download Maven from [Apache Maven](https://maven.apache.org/download.cgi)
2. Extract to a folder (e.g., `C:\Program Files\Apache\maven`)
3. Add the `bin` directory to your PATH environment variable
4. Verify installation:
   ```bash
   mvn -version
   ```

**macOS (using Homebrew):**
```bash
brew install maven
```

**Linux (Ubuntu/Debian):**
```bash
sudo apt install maven
```

### Step 2: Clone or Download the Source

Clone the repository or download and extract the source code to a local directory.

### Step 3: Build the Plugin

Open a terminal in the project root directory (where `pom.xml` is located) and run:

```bash
mvn clean package
```

This will:
1. Clean any previous build artifacts
2. Compile the source code
3. Package the plugin into a JAR file

### Step 4: Locate the Built JAR

After a successful build, the compiled plugin JAR will be located at:

```
target/hardcoreruns-1.3.jar
```

### Step 5: Install the Plugin

1. Copy the JAR file to your PaperMC server's `plugins` folder
2. Restart or reload your server
3. The plugin will generate a `config.yml` file on first run

## Configuration

The plugin creates a `config.yml` in its data folder with the following options:

```yaml
resetCount: 0      # Number of failed runs
winCount: 0        # Number of successful runs
linkedDeath: true  # true = Linked Death mode, false = Elimination mode
```

## Troubleshooting

### "Java version mismatch" error
Ensure you have JDK 21 installed and that it's set as your default Java version. Check with:
```bash
java -version
javac -version
```

### "Maven not found" error
Make sure Maven is installed and added to your system PATH. Verify with:
```bash
mvn -version
```

### Build fails with dependency errors
Maven needs internet access to download dependencies from the PaperMC repository. Ensure you have a working internet connection.

## Contributing / Adding Features

Want to add new features or fix bugs? Here's how to get started:

### Project Structure

```
src/main/java/com/hardcore/
└── HardcoreRuns.java    # Main plugin class (all logic is here)

src/main/resources/
├── plugin.yml           # Plugin metadata and commands
└── config.yml           # Default configuration
```

### Development Setup

1. **Import the project** into your IDE (IntelliJ IDEA or Eclipse recommended)
2. **Let Maven resolve dependencies** - your IDE should do this automatically
3. **Make your changes** to `HardcoreRuns.java`

### Adding a New Command

1. Register the command in `src/main/resources/plugin.yml`:
   ```yaml
   commands:
     yournewcommand:
       description: What your command does
       permission: hardcoreruns.admin
   ```

2. Add command handling in `HardcoreRuns.java` inside the `onCommand` method:
   ```java
   if (command.getName().equalsIgnoreCase("yournewcommand")) {
       // Your command logic here
       return true;
   }
   ```

### Adding a New Event Listener

The main class already implements `Listener`. Add your event handler method:

```java
@EventHandler
public void onYourEvent(YourEventType event) {
    // Your logic here
}
```

### Testing Your Changes

1. Build the plugin:
   ```bash
   mvn clean package
   ```

2. Copy `target/hardcoreruns-1.3.jar` to your test server's `plugins` folder

3. Restart the server and test your changes

### Submitting Changes

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/my-new-feature`)
3. Commit your changes (`git commit -m "Add my new feature"`)
4. Push to your branch (`git push origin feature/my-new-feature`)
5. Open a Pull Request

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
