package com.sleeperbuild.app

data class ExerciseRow(
    val name: String = "",
    val weight: String = "",
    val sets: String = "",
    val reps: String = ""
) {
    fun summary(): String {
        val parts = mutableListOf(name)
        if (weight.isNotBlank()) parts.add("$weight kg")
        if (sets.isNotBlank() || reps.isNotBlank()) parts.add("${sets.ifBlank { "?" }} × ${reps.ifBlank { "?" }}")
        return parts.joinToString(" – ")
    }

    fun volume(): Double {
        val w = weight.toDoubleOrNull() ?: return 0.0
        val s = sets.toIntOrNull() ?: return 0.0
        val r = reps.toIntOrNull() ?: return 0.0
        return w * s * r
    }
}

data class Workout(
    val id: Long,
    val date: String,
    val type: String,
    val exercises: List<ExerciseRow>,
    val details: String,
    val cardio: String,
    val stretching: String,
    val effort: String,
    val notes: String
)

data class Measurement(val date: String, val weight: Double?, val waist: Double?)

data class FoodEntry(
    val id: Long,
    val date: String,
    val meal: String,
    val name: String,
    val calories: Int,
    val protein: Int
)

data class GroceryItem(val id: Long, val name: String, val checked: Boolean)

data class LibExercise(val group: String, val name: String, val how: String)

val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
val MEAL_SLOTS = listOf("Breakfast", "Lunch", "Dinner", "Snack")
val WORKOUT_TYPES = listOf(
    "Legs + Core", "Chest + Shoulders + Triceps", "Back + Biceps",
    "Upper Body", "Full Body", "Cardio / Recovery"
)
val EFFORTS = listOf("Easy", "Moderate", "Hard")

val LIBRARY = listOf(
    LibExercise("Chest", "Dumbbell bench press", "Lie on a bench, feet flat. Lower the dumbbells to chest level with elbows about 45° from your body, then press up without locking out hard."),
    LibExercise("Chest", "Incline dumbbell press", "Bench at 30–45°. Press the dumbbells up and slightly together, lower slowly until you feel a stretch across the upper chest."),
    LibExercise("Chest", "Pec deck / chest fly", "Sit with back flat against the pad. Bring the handles together in a wide arc, pause, and return slowly. Keep shoulders down."),
    LibExercise("Chest", "Push-up", "Hands under shoulders, body in a straight line. Lower chest to just above the floor and push back up. Use knees or an incline if needed."),
    LibExercise("Back", "Lat pulldown", "Grip slightly wider than shoulders. Pull the bar to upper chest by driving elbows down, chest up. Don't swing or lean far back."),
    LibExercise("Back", "Seated cable row", "Sit tall, slight knee bend. Pull the handle to your lower ribs, squeezing shoulder blades together, then return with control."),
    LibExercise("Back", "Assisted pull-up", "Use the assist weight so you can do controlled reps. Start from a full hang, pull chest toward the bar, lower slowly."),
    LibExercise("Back", "One-arm dumbbell row", "Hand and knee on a bench, back flat. Pull the dumbbell toward your hip, elbow close to the body, lower fully."),
    LibExercise("Shoulders", "Dumbbell shoulder press", "Seated or standing, dumbbells at shoulder height. Press overhead until arms are nearly straight, lower slowly. Brace your core."),
    LibExercise("Shoulders", "Lateral raise", "Light dumbbells, slight elbow bend. Raise arms out to shoulder height, lead with the elbows, lower slowly. No swinging."),
    LibExercise("Shoulders", "Reverse fly", "Hinge forward with a flat back. Raise arms out to the sides, squeezing the rear shoulders, and lower under control."),
    LibExercise("Biceps", "Dumbbell curl", "Elbows pinned at your sides. Curl up, squeeze at the top, and lower for 2–3 seconds. Avoid swinging your torso."),
    LibExercise("Biceps", "Hammer curl", "Palms facing each other. Curl the dumbbells up keeping wrists neutral, then lower slowly."),
    LibExercise("Biceps", "Incline curl", "Sit back on an incline bench with arms hanging. Curl up without moving the upper arms; gives a deep stretch at the bottom."),
    LibExercise("Triceps", "Rope pushdown", "Elbows tucked at your sides. Push the rope down and spread the ends at the bottom, then return until forearms are parallel to the floor."),
    LibExercise("Triceps", "Overhead extension", "Hold one dumbbell overhead with both hands. Lower behind your head by bending the elbows, then extend. Keep elbows pointing forward."),
    LibExercise("Triceps", "Assisted dip", "Use assist weight. Lower until upper arms are about parallel to the floor, then press up. Stop if your shoulders pinch."),
    LibExercise("Legs", "Leg press", "Feet shoulder-width on the platform. Lower until knees reach about 90°, press through your heels. Never lock the knees hard."),
    LibExercise("Legs", "Goblet squat", "Hold a dumbbell at your chest. Sit down between your knees keeping chest tall and heels down, then stand up."),
    LibExercise("Legs", "Seated leg curl", "Adjust the pad above your heels. Curl the pad down and back, pause, and return slowly."),
    LibExercise("Legs", "Romanian deadlift", "Soft knees, flat back. Push hips back lowering the weights along your legs until you feel a hamstring stretch, then drive hips forward."),
    LibExercise("Legs", "Walking lunge", "Step forward, lower until both knees bend about 90°, then push through the front heel into the next step. Keep your torso upright."),
    LibExercise("Legs", "Calf raise", "Rise onto the balls of your feet, pause at the top, and lower below the step level for a full stretch."),
    LibExercise("Core", "Plank", "Forearms under shoulders, body in a straight line. Squeeze glutes and abs; don't let the hips sag. Build from 20–60 seconds."),
    LibExercise("Core", "Reverse crunch", "Lie on your back, knees bent. Curl your hips off the floor by lifting knees toward the chest, then lower slowly."),
    LibExercise("Core", "Dead bug", "On your back, arms up and knees at 90°. Lower the opposite arm and leg slowly while your lower back stays pressed down."),
    LibExercise("Core", "Bird dog", "On hands and knees. Extend opposite arm and leg, hold 2 seconds without rotating your hips, switch sides."),
    LibExercise("Cardio", "Treadmill incline walk", "Set a 5–10% incline and a brisk pace you can talk through. Avoid holding the rails if you can."),
    LibExercise("Cardio", "Stationary bike", "Adjust the seat so your knee is slightly bent at the bottom. Keep a steady cadence; add resistance for intervals."),
    LibExercise("Stretch", "Hamstring stretch", "Sit or stand with one leg extended, heel down. Hinge from the hips until you feel a stretch. Hold 20–30 seconds."),
    LibExercise("Stretch", "Quad stretch", "Standing, pull one heel toward your glute with knees together. Keep hips tucked. Hold 20–30 seconds per side."),
    LibExercise("Stretch", "Doorway chest stretch", "Forearm on a door frame, elbow at shoulder height. Step through gently until the chest stretches. Hold 20–30 seconds.")
)
