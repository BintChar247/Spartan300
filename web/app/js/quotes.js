// Keep in step with app/src/main/java/com/spartan30/data/Quotes.kt, where each source was checked.
export const APP_AUTHOR = 'Spartan 30';

export const QUOTES = [
  { text: "In my family, we don't quit.", author: "Joe De Sena, Spartan Race founder", source: "Sports Illustrated, Sept 2016" },
  { text: "Your main obstacle is you. You are also your greatest opportunity.", author: "Joe De Sena, Spartan Race founder", source: "Sports Illustrated, Sept 2016" },
  { text: "A work ethic will get you through pretty much anything.", author: "Joe De Sena, Spartan Race founder", source: "Sports Illustrated, Apr 2015" },
  { text: "Perseverance is the thing that's gotten me where I am.", author: "Joe De Sena, Spartan Race founder", source: "Sports Illustrated, Apr 2015" },
  { text: "Stop complaining about the small stuff and focus on what really matters.", author: "Joe De Sena, Spartan Race founder", source: "Art of Manliness podcast #63" },
  { text: "Step one is commit.", author: "Joe De Sena, Spartan Race founder", source: "Art of Manliness podcast #63" },
  { text: "Suffer now, and live the rest of your life as a champion.", author: "Muhammad Ali", source: "Newsweek, 1978" },
  { text: "The will must be stronger than the skill.", author: "Muhammad Ali", source: "Muhammad Ali Center" },
  { text: "Champions aren't made in gyms.", author: "Muhammad Ali", source: "Muhammad Ali Center" },
  { text: "No human is limited.", author: "Eliud Kipchoge", source: "After the first sub-2-hour marathon, Vienna 2019" },
  { text: "I've failed over and over and over again in my life. And that is why I succeed.", author: "Michael Jordan", source: "Nike \"Failure\" ad, 1997" },
  { text: "Come and take them.", author: "King Leonidas at Thermopylae", source: "Plutarch, Sayings of Spartans" },
  { text: "Then we shall fight in the shade.", author: "Dienekes of Sparta", source: "Herodotus, Histories 7.226" },
  { text: "Either this or upon this.", author: "A Spartan mother, handing her son his shield", source: "Plutarch, Sayings of Spartan Women" },
  { text: "The plank does not care how you feel. Hold the line.", author: APP_AUTHOR, source: "Original" },
  { text: "Sweat is just weakness leaving in formation.", author: APP_AUTHOR, source: "Original" },
  { text: "Rest like a soldier, not like a tourist.", author: APP_AUTHOR, source: "Original" },
  { text: "Every rep is a brick in the wall.", author: APP_AUTHOR, source: "Original" },
  { text: "Breathe through the nose. Spartans don't gasp.", author: APP_AUTHOR, source: "Original" },
  { text: "You did not come this far to only come this far.", author: APP_AUTHOR, source: "Original" },
];

/** A shuffled order for one session, so quotes don't repeat until all have been shown. */
export function shuffled(random = Math.random) {
  const a = [...QUOTES];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(random() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}
