package com.skillvexa.app

data class Mcq(val q: String, val options: List<String>, val correct: Int)

/** Topic question bank. Unknown topics get a general learning quiz. Max 20, pass >80%. */
object QuizBank {
    private fun bank(vararg items: Triple<String, List<String>, Int>) =
        items.map { Mcq(it.first, it.second, it.third) }

    private val python = bank(
        Triple("Which symbol starts a comment in Python?", listOf("//", "#", "/*", "--"), 1),
        Triple("Which keyword defines a function?", listOf("func", "define", "def", "function"), 2),
        Triple("What type is [1, 2, 3]?", listOf("Tuple", "List", "Set", "Dict"), 1),
        Triple("Which prints output?", listOf("echo()", "print()", "log()", "write()"), 1),
        Triple("How do you start a for loop?", listOf("for x in items:", "foreach x", "loop x", "for (x)"), 0),
        Triple("Which is immutable?", listOf("List", "Dict", "Tuple", "Set"), 2),
        Triple("len('abc') returns?", listOf("2", "3", "4", "Error"), 1),
        Triple("Which imports a module?", listOf("include", "using", "import", "require"), 2),
        Triple("What does == check?", listOf("Assignment", "Equality", "Identity only", "Type"), 1),
        Triple("Which creates a dictionary?", listOf("[]", "()", "{}", "<>"), 2),
    )
    private val java = bank(
        Triple("Java code runs on?", listOf("JVM", "Browser only", "GPU", "BIOS"), 0),
        Triple("Entry method is?", listOf("start()", "main()", "run()", "init()"), 1),
        Triple("Which keyword creates an object?", listOf("make", "new", "create", "object"), 1),
        Triple("Which type stores whole numbers?", listOf("float", "boolean", "int", "char only"), 2),
        Triple("Inheritance uses?", listOf("implements only", "extends", "inherits", "super class"), 1),
        Triple("Which is not primitive?", listOf("int", "double", "String", "boolean"), 2),
        Triple("String comparison should use?", listOf("==", "equals()", "=", "same()"), 1),
        Triple("Which loop runs at least once?", listOf("for", "while", "do-while", "foreach"), 2),
        Triple("Access modifier for everywhere?", listOf("private", "protected", "public", "default"), 2),
        Triple("Array length is accessed by?", listOf("length()", "size()", "length", "count"), 2),
    )
    private val design = bank(
        Triple("Photoshop layers are used to?", listOf("Delete files", "Stack/edit elements separately", "Print only", "Compress"), 1),
        Triple("Vector graphics are best for?", listOf("Photos", "Logos that scale", "Videos", "Audio"), 1),
        Triple("RGB is mainly for?", listOf("Print", "Screens", "Paper", "Fabric"), 1),
        Triple("CMYK is mainly for?", listOf("Screens", "Print", "Web", "Mobile"), 1),
        Triple("Pen tool creates?", listOf("Paths", "Audio", "Tables", "Code"), 0),
        Triple("Contrast helps?", listOf("Hide text", "Readability", "File size", "Speed"), 1),
        Triple("Which format supports transparency?", listOf("JPG", "PNG", "BMP", "TXT"), 1),
        Triple("Typography means?", listOf("Colour mixing", "Type/text design", "Photo editing", "Printing"), 1),
        Triple("White space in design?", listOf("Wasted area", "Improves clarity", "Error", "Border only"), 1),
        Triple("Illustrator is mainly?", listOf("Video editor", "Vector editor", "Browser", "Spreadsheet"), 1),
    )
    private val web = bank(
        Triple("HTML is used for?", listOf("Styling", "Page structure", "Database", "Hosting"), 1),
        Triple("CSS is used for?", listOf("Structure", "Styling", "Server", "Email"), 1),
        Triple("JavaScript adds?", listOf("Interactivity", "Hardware", "Printing", "Fonts only"), 0),
        Triple("Which declares a variable in JS?", listOf("var/let/const", "dim", "int", "string"), 0),
        Triple("React components return?", listOf("SQL", "JSX/UI", "CSS file", "JSON only"), 1),
        Triple("DOM means?", listOf("Document Object Model", "Data Order Method", "Design of Mobile", "Domain"), 0),
        Triple("Which tag makes a link?", listOf("<link> only", "<a>", "<href>", "<url>"), 1),
        Triple("Flexbox helps with?", listOf("Layout", "Database", "Audio", "Security"), 0),
        Triple("console.log is for?", listOf("Styling", "Debugging output", "Hosting", "Login"), 1),
        Triple("Responsive design means?", listOf("Fast server", "Works on all screen sizes", "Dark mode", "Animations"), 1),
    )
    private val general = bank(
        Triple("Best way to finish a course?", listOf("Skip videos", "Watch in order + practice", "Only quiz", "Random order"), 1),
        Triple("Practice after each lesson helps?", listOf("Forget faster", "Remember & apply", "Nothing", "Slow phone"), 1),
        Triple("If a topic is hard you should?", listOf("Quit", "Rewatch + notes", "Skip forever", "Guess"), 1),
        Triple("Notes are useful to?", listOf("Revise quickly", "Fill storage", "Hide screen", "None"), 0),
        Triple("Daily learning habit builds?", listOf("Confusion", "Consistency", "Delay", "Nothing"), 1),
        Triple("A project after a course shows?", listOf("Luck", "Applied skill", "Speed only", "Nothing"), 1),
        Triple("Asking questions helps?", listOf("Clear doubts", "Waste time", "Nothing", "Errors"), 0),
        Triple("Revision before quiz helps?", listOf("Score better", "Forget", "Nothing", "Slow app"), 0),
        Triple("Setting a goal keeps you?", listOf("Distracted", "Focused", "Tired", "Offline"), 1),
        Triple("Completing lessons in order gives?", listOf("Gaps", "Strong foundation", "Confusion", "Nothing"), 1),
    )

    fun forCourse(course: Course): List<Mcq> {
        val t = (course.title + course.category).lowercase()
        val base = when {
            "python" in t -> python
            "java" in t && "javascript" !in t -> java
            "photoshop" in t || "illustrator" in t || "design" in t -> design
            "javascript" in t || "react" in t || "web" in t -> web
            else -> general
        }
        // Repeat with shuffled options to reach up to 20 without inventing wrong facts.
        val extra = base.map { m ->
            val opts = m.options.shuffled()
            Mcq(m.q, opts, opts.indexOf(m.options[m.correct]))
        }
        return (base + extra).take(20)
    }
}
