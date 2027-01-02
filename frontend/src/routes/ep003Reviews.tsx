import { lazy, type ComponentType } from 'react';

type Review = ComponentType;
const review = (load: () => Promise<Review>) => lazy(async () => ({default: await load()}));

/** Historical EP003 review screens. Only the full master is still linked; SHOT routes redirect to it. */
export const EP003_REVIEWS: Record<string, Review> = {
  '#/ep003/full': review(async () => (await import('../components/Ep003CumulativeFullVideo')).Ep003CumulativeFullVideo),
  '#/ep003/corrected/full': review(async () => (await import('../components/Ep003CorrectedTenShotFullWip')).Ep003CorrectedTenShotFullWip),
  '#/ep003/shot07/v2': review(async () => (await import('../components/Ep003Shot07V2DirectorReview')).Ep003Shot07V2DirectorReview),
  '#/ep003/shot07/v3': review(async () => (await import('../components/Ep003Shot07V3DirectorReview')).Ep003Shot07V3DirectorReview),
  '#/ep003/shot08/v1': review(async () => (await import('../components/Ep003Shot08V1DirectorReview')).Ep003Shot08V1DirectorReview),
  '#/ep003/shot08/v2': review(async () => (await import('../components/Ep003Shot08V2DirectorReview')).Ep003Shot08V2DirectorReview),
  '#/ep003/shot08/v3': review(async () => (await import('../components/Ep003Shot08V3DirectorReview')).Ep003Shot08V3DirectorReview),
  '#/ep003/shot08/v4': review(async () => (await import('../components/Ep003Shot08V4DirectorReview')).Ep003Shot08V4DirectorReview),
  '#/ep003/shot09/v1': review(async () => (await import('../components/Ep003Shot09V1DirectorReview')).Ep003Shot09V1DirectorReview),
  '#/ep003/shot09/v2': review(async () => (await import('../components/Ep003Shot09V2DirectorReview')).Ep003Shot09V2DirectorReview),
  '#/ep003/shot09/v3': review(async () => (await import('../components/Ep003Shot09V3DirectorReview')).Ep003Shot09V3DirectorReview),
  '#/ep003/shot10/v1': review(async () => (await import('../components/Ep003Shot10V1DirectorReview')).Ep003Shot10V1DirectorReview),
  '#/ep003/shot10/v2': review(async () => (await import('../components/Ep003Shot10V2DirectorReview')).Ep003Shot10V2DirectorReview),
  '#/ep003/shot11/v1': review(async () => (await import('../components/Ep003Shot11V1DirectorReview')).Ep003Shot11V1DirectorReview)
};
