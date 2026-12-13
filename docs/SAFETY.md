# Safety limitations and supervised use

VisionGuide AI is an experimental visual-description aid, not a certified mobility device.

- Image-left, image-centre, and image-right are camera-frame regions only.
- The app does not estimate physical distance or verify that an object is in the user's walking path.
- No detection result must be interpreted as proof that a path, crossing, stairway, or road is safe.
- Absence of detections never means an area is clear.
- The current ML Kit base model is not a validated obstacle/hazard detector.
- Spoken detections can be missed, delayed, or incorrect. A confidence value from a coarse label is not a safety probability.
- Do not use this build to decide when to cross a road or where to walk.
- Continue using a white cane, guide dog, mobility training, and assistance from trusted people as appropriate.

Before accessibility evaluation, test in a controlled setting with a sighted supervisor and collect false-positive and false-negative data. Automated tests do not establish safety.
