
    // JARVIS-STYLE HOLOGRAPHIC REACTOR CORE

    public class HolographicCoreView extends View {

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float rotation = 0;
        float pulse = 0;
        ValueAnimator animator;

        public HolographicCoreView(Context context) {
            super(context);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();

            animator = ValueAnimator.ofFloat(0, 360);
            animator.setDuration(7000);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());

            animator.addUpdateListener(a -> {
                rotation = (float) a.getAnimatedValue();
                pulse = (float) Math.sin(
                        Math.toRadians(rotation * 2));
                invalidate();
            });

            animator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            super.onDetachedFromWindow();
        }

        void glow(Canvas c, float x, float y,
                  float r, int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(
                    x, y, r,
                    new int[] {
                            color,
                            Color.argb(35, 0, 150, 255),
                            Color.TRANSPARENT
                    },
                    null, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, paint);
            paint.setShader(null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float d = getResources()
                    .getDisplayMetrics().density;

            float r = Math.min(getWidth(), getHeight()) * 0.29f;

            canvas.save();

            // Reactor background glow
            glow(canvas, cx, cy, r * 2.5f,
                    Color.argb(100, 0, 160, 255));

            // Outer energy rings
            for (int i = 0; i < 3; i++) {
                canvas.save();
                canvas.rotate(
                        rotation * (i % 2 == 0 ? 1 : -1)
                        * (0.5f + i * 0.25f), cx, cy);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth((2.5f - i * 0.4f) * d);
                paint.setColor(Color.argb(
                        150 + i * 30, 0, 190, 255));

                RectF oval = new RectF(
                        cx - r * (1.35f + i * 0.19f),
                        cy - r * (1.35f + i * 0.19f),
                        cx + r * (1.35f + i * 0.19f),
                        cy + r * (1.35f + i * 0.19f));

                canvas.scale(1f, 0.55f, cx, cy);

                canvas.drawArc(oval,
                        0, 100, false, paint);
                canvas.drawArc(oval,
                        145, 75, false, paint);
                canvas.drawArc(oval,
                        260, 65, false, paint);

                canvas.restore();
            }

            // Inner reactor turbine
            canvas.save();
            canvas.rotate(-rotation * 1.8f, cx, cy);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setColor(Color.rgb(0, 220, 255));

            RectF turbine = new RectF(
                    cx - r * 0.95f,
                    cy - r * 0.95f,
                    cx + r * 0.95f,
                    cy + r * 0.95f);

            for (int i = 0; i < 8; i++) {
                canvas.drawArc(
                        turbine, i * 45, 25,
                        false, paint);
            }
            canvas.restore();

            // Energy particles
            paint.setStyle(Paint.Style.FILL);

            for (int i = 0; i < 18; i++) {
                double a = Math.toRadians(
                        rotation * (i % 2 == 0 ? 1 : -1)
                        + i * 20);

                float orbit = r * (1.05f + (i % 3) * 0.2f);

                float x = cx + (float) Math.cos(a) * orbit;
                float y = cy + (float) Math.sin(a)
                        * orbit * 0.65f;

                glow(canvas, x, y, 9 * d,
                        Color.argb(180, 0, 210, 255));

                paint.setColor(Color.WHITE);
                canvas.drawCircle(x, y, 2.2f * d, paint);
            }

            // Central energy sphere
            glow(canvas, cx, cy, r * 1.05f,
                    Color.argb(180, 0, 180, 255));

            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(
                    cx - r * 0.2f,
                    cy - r * 0.2f,
                    r * (0.85f + pulse * 0.025f),
                    new int[] {
                            Color.rgb(100, 235, 255),
                            Color.rgb(0, 115, 205),
                            Color.rgb(4, 30, 75),
                            Color.rgb(2, 10, 30)
                    },
                    null, Shader.TileMode.CLAMP));

            canvas.drawCircle(cx, cy,
                    r * (0.78f + pulse * 0.015f), paint);
            paint.setShader(null);

            // Bright sphere outline
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setColor(Color.rgb(80, 235, 255));

            canvas.drawCircle(cx, cy, r * 0.78f, paint);

            // Central light
            glow(canvas, cx, cy, r * 0.35f,
                    Color.argb(170, 0, 220, 255));

            // X23 identity
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create(
                    "sans-serif-light", Typeface.BOLD));
            paint.setTextSize(31 * d);
            paint.setColor(Color.WHITE);

            canvas.drawText("X23", cx, cy + 10 * d, paint);

            // Reactor status
            paint.setTextSize(9 * d);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setColor(Color.rgb(0, 220, 255));

            canvas.drawText(
                    "JARVIS REACTOR CORE",
                    cx, cy + r * 1.75f, paint);

            canvas.restore();
        }
    }
}
