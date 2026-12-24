// The hard-coded 30:00 plan. Keep in step with app/src/main/java/com/spartan30/data/Workout.kt
// (web/tests/parity.test.mjs fails if the two drift apart).
export const PLAN = {
  warmUpSec: 60, workSec: 40, restSec: 20, blockRestSec: 30, cooldownSec: 60,
  warmUp: [
    { name: "Jumping Jacks", cue: "Light on the toes, full arm reach overhead.", anim: "JUMPING_JACKS" },
    { name: "World's Greatest Stretch", cue: "Deep lunge, elbow to instep, rotate and reach to the sky.", anim: "WORLDS_GREATEST_STRETCH", switchAt: 30 },
    { name: "Inchworm Walkouts", cue: "Hinge, walk the hands out to plank, walk back with soft knees.", anim: "INCHWORM" },
    { name: "Bodyweight Squats + Arm Circles", cue: "Chest proud, sit between the heels, big slow circles.", anim: "SQUAT_ARM_CIRCLES" },
  ],
  blocks: [
    {
      number: 1, title: "Phalanx Push & Drive",
      exercises: [
        { name: "Tempo Push-Ups", cue: "Three seconds down, one second up. Body like a spear.", anim: "TEMPO_PUSH_UP" },
        { name: "Reverse Lunges", cue: "Step back, back knee kisses the floor, alternate legs.", anim: "REVERSE_LUNGE" },
        { name: "Forearm Plank Shoulder Taps", cue: "Hips square and still. Tap, plant, switch.", anim: "PLANK_SHOULDER_TAPS" },
        { name: "Glute Bridge March", cue: "Hips high and level while the knees march.", anim: "GLUTE_BRIDGE_MARCH" },
        { name: "Mountain Climbers", cue: "Shoulders over wrists, drive the knees fast.", anim: "MOUNTAIN_CLIMBERS" },
      ],
    },
    {
      number: 2, title: "Shield & Rotation",
      exercises: [
        { name: "Pike Push-Ups", cue: "Hips high, lower the crown of the head between the hands.", anim: "PIKE_PUSH_UP" },
        { name: "Split Squat Pulses", cue: "Stay low, short pulses, front knee tracks the toes.", anim: "SPLIT_SQUAT_PULSES", switchAt: 20 },
        { name: "Side Plank Hip Dips", cue: "Elbow under shoulder, dip the hip and drive it high.", anim: "SIDE_PLANK_HIP_DIPS", switchAt: 20 },
        { name: "Superman Swimmers", cue: "Chest and thighs lifted, sweep the arms like oars.", anim: "SUPERMAN_SWIMMERS" },
        { name: "Skater Hops", cue: "Bound side to side, land soft on one leg.", anim: "SKATER_HOPS" },
      ],
    },
    {
      number: 3, title: "Spear Power",
      exercises: [
        { name: "Decline Push-Ups", cue: "Feet raised, ribs down, press the floor away.", anim: "DECLINE_PUSH_UP", low: { name: "Standard Push-Ups", cue: "Hands under shoulders, chest to fist height.", anim: "PUSH_UP" } },
        { name: "Jump Squats", cue: "Load the hips, explode up, land soft.", anim: "JUMP_SQUAT", low: { name: "Fast Air Squats", cue: "Quick tempo, full depth, no jump.", anim: "AIR_SQUAT" } },
        { name: "Bear Crawl Forward & Back", cue: "Knees hover an inch off the floor, opposite hand and foot.", anim: "BEAR_CRAWL" },
        { name: "Bird-Dog Crunch", cue: "Reach long, then crunch elbow to knee under the body.", anim: "BIRD_DOG_CRUNCH", switchAt: 20 },
        { name: "Burpees", cue: "Chest to floor, snap the feet in, jump and clap overhead.", anim: "BURPEE", low: { name: "Step-Back Burpees", cue: "Step back one leg at a time, stand tall and reach.", anim: "STEP_BACK_BURPEE" } },
      ],
    },
    {
      number: 4, title: "Last Stand Finisher",
      exercises: [
        { name: "Diamond Push-Ups", cue: "Hands close, elbows brush the ribs. Close-grip is fine.", anim: "DIAMOND_PUSH_UP" },
        { name: "Wall Sit", cue: "Thighs parallel, back flat on the wall. Hold the line.", anim: "WALL_SIT" },
        { name: "Hollow-Body Hold", cue: "Low back glued to the floor, arms and legs long.", anim: "HOLLOW_BODY_HOLD" },
        { name: "Prone Y-T-W Raises", cue: "Thumbs up, squeeze the shoulder blades on every letter.", anim: "PRONE_YTW" },
        { name: "High Knees", cue: "Knees to hip height, fast arms. Empty the tank.", anim: "HIGH_KNEES" },
      ],
    },
  ],
  cooldown: [
    { name: "Child's Pose with Lateral Reach", cue: "Sink the hips to the heels, walk both hands to one side.", anim: "CHILDS_POSE_REACH", switchAt: 30 },
    { name: "Supine Figure-4 Stretch", cue: "Ankle over knee, pull the thigh in gently.", anim: "FIGURE_FOUR", switchAt: 30 },
    { name: "Open-Book Thoracic Rotations", cue: "Knees stacked, open the top arm and follow it with the eyes.", anim: "OPEN_BOOK", switchAt: 30 },
    { name: "Nasal Box Breathing", cue: "In 4, hold 4, out 4, hold 4. Through the nose.", anim: "BOX_BREATHING" },
  ],
};

export const PHASE = {
  WARM_UP: 'WARM-UP', WORK: 'WORK', REST: 'REST', BLOCK_REST: 'BLOCK REST', COOLDOWN: 'COOLDOWN',
};

export const isRest = (interval) => interval.phase === PHASE.REST || interval.phase === PHASE.BLOCK_REST;

/** The exercise as performed: the low-impact version when that mode is on and one exists. */
export const variant = (ex, lowImpact) => (lowImpact && ex.low ? { ...ex, ...ex.low } : ex);

/** Flattens the plan into the exact sequence of timed intervals. */
export function timeline(plan = PLAN) {
  const out = [];
  const add = (phase, sec, exercise, section, title, station, count) =>
    out.push({ phase, sec, exercise, section, title, station, count });
  plan.warmUp.forEach((ex, i) =>
    add(PHASE.WARM_UP, plan.warmUpSec, ex, 'WARM-UP', 'Prepare for battle', i + 1, plan.warmUp.length));
  for (const block of plan.blocks) {
    const section = `BLOCK ${block.number}`;
    const n = block.exercises.length;
    block.exercises.forEach((ex, i) => {
      add(PHASE.WORK, plan.workSec, ex, section, block.title, i + 1, n);
      add(PHASE.REST, plan.restSec, null, section, block.title, i + 1, n);
    });
    add(PHASE.BLOCK_REST, plan.blockRestSec, null, section, block.title, n, n);
  }
  plan.cooldown.forEach((ex, i) =>
    add(PHASE.COOLDOWN, plan.cooldownSec, ex, 'COOLDOWN', 'Recover like a king', i + 1, plan.cooldown.length));
  out.forEach((interval, i) => {
    interval.next = out.slice(i + 1).find((x) => x.exercise)?.exercise ?? null;
  });
  return out;
}
