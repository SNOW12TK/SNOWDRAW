package com.example.data

import com.example.model.MangaPanel
import com.example.model.PanelPoint
import java.util.UUID

data class MangaTemplate(
    val id: String,
    val name: String,
    val group: String, // "Single", "Two", "Three", "Four", "Five", "Six", "Special"
    val description: String,
    val builder: () -> List<MangaPanel>
)

private fun rectPanel(
    name: String,
    l: Float,
    t: Float,
    r: Float,
    b: Float,
    order: Int,
    border: Float = 6f
): MangaPanel = MangaPanel(
    id = UUID.randomUUID().toString(),
    name = name,
    vertices = listOf(
        PanelPoint(l, t),
        PanelPoint(r, t),
        PanelPoint(r, b),
        PanelPoint(l, b)
    ),
    borderWidthPx = border,
    orderIndex = order
)

private fun polyPanel(
    name: String,
    pts: List<Pair<Float, Float>>,
    order: Int,
    border: Float = 6f
): MangaPanel = MangaPanel(
    id = UUID.randomUUID().toString(),
    name = name,
    vertices = pts.map { PanelPoint(it.first, it.second) },
    borderWidthPx = border,
    orderIndex = order
)

object MangaTemplates {

    val all: List<MangaTemplate> = listOf(
        // ─── SINGLE PANEL ───
        MangaTemplate("s1", "Full Page", "Single", "Full-frame dramatic splash") {
            listOf(rectPanel("Panel 1", 0.04f, 0.04f, 0.96f, 0.96f, 0))
        },
        MangaTemplate("s2", "One Horizontal", "Single", "Wide cinematic frame") {
            listOf(rectPanel("Panel 1", 0.04f, 0.28f, 0.96f, 0.72f, 0))
        },
        MangaTemplate("s3", "One Vertical", "Single", "Tall character reveal") {
            listOf(rectPanel("Panel 1", 0.22f, 0.04f, 0.78f, 0.96f, 0))
        },

        // ─── TWO PANEL ───
        MangaTemplate("t1", "Two Horizontal", "Two", "Stacked top & bottom") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.96f, 0.485f, 0),
                rectPanel("Panel 2", 0.04f, 0.515f, 0.96f, 0.96f, 1)
            )
        },
        MangaTemplate("t2", "Two Vertical", "Two", "Side-by-side split") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.485f, 0.96f, 0),
                rectPanel("Panel 2", 0.515f, 0.04f, 0.96f, 0.96f, 1)
            )
        },
        MangaTemplate("t3", "Large + Small", "Two", "Hero top, reaction below") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.96f, 0.65f, 0),
                rectPanel("Panel 2", 0.04f, 0.68f, 0.96f, 0.96f, 1)
            )
        },
        MangaTemplate("t4", "Diagonal Split", "Two", "Dynamic angled showdown") {
            listOf(
                polyPanel("Panel 1", listOf(0.04f to 0.04f, 0.96f to 0.04f, 0.96f to 0.42f, 0.04f to 0.58f), 0),
                polyPanel("Panel 2", listOf(0.04f to 0.61f, 0.96f to 0.45f, 0.96f to 0.96f, 0.04f to 0.96f), 1)
            )
        },

        // ─── THREE PANEL ───
        MangaTemplate("th1", "Three Horizontal", "Three", "Classic triple stack") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.96f, 0.32f, 0),
                rectPanel("Panel 2", 0.04f, 0.35f, 0.96f, 0.65f, 1),
                rectPanel("Panel 3", 0.04f, 0.68f, 0.96f, 0.96f, 2)
            )
        },
        MangaTemplate("th2", "Three Vertical", "Three", "Triptych side columns") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.32f, 0.96f, 0),
                rectPanel("Panel 2", 0.35f, 0.04f, 0.65f, 0.96f, 1),
                rectPanel("Panel 3", 0.68f, 0.04f, 0.96f, 0.96f, 2)
            )
        },
        MangaTemplate("th3", "Large + 2 Small", "Three", "Establishing top + dual bottom") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.96f, 0.56f, 0),
                rectPanel("Panel 2", 0.04f, 0.59f, 0.485f, 0.96f, 1),
                rectPanel("Panel 3", 0.515f, 0.59f, 0.96f, 0.96f, 2)
            )
        },
        MangaTemplate("th4", "Asymmetrical 3", "Three", "Action diagonal slant") {
            listOf(
                polyPanel("Panel 1", listOf(0.04f to 0.04f, 0.96f to 0.04f, 0.96f to 0.36f, 0.04f to 0.46f), 0),
                polyPanel("Panel 2", listOf(0.04f to 0.49f, 0.62f to 0.42f, 0.56f to 0.96f, 0.04f to 0.96f), 1),
                polyPanel("Panel 3", listOf(0.65f to 0.415f, 0.96f to 0.39f, 0.96f to 0.96f, 0.59f to 0.96f), 2)
            )
        },

        // ─── FOUR PANEL ───
        MangaTemplate("f1", "4-Koma Equal", "Four", "Classic 4-strip comedy layout") {
            listOf(
                rectPanel("Panel 1", 0.14f, 0.04f, 0.86f, 0.25f, 0),
                rectPanel("Panel 2", 0.14f, 0.275f, 0.86f, 0.485f, 1),
                rectPanel("Panel 3", 0.14f, 0.51f, 0.86f, 0.72f, 2),
                rectPanel("Panel 4", 0.14f, 0.745f, 0.86f, 0.96f, 3)
            )
        },
        MangaTemplate("f2", "2 Top / 2 Bottom", "Four", "Balanced quadrant grid") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.485f, 0.485f, 0),
                rectPanel("Panel 2", 0.515f, 0.04f, 0.96f, 0.485f, 1),
                rectPanel("Panel 3", 0.04f, 0.515f, 0.485f, 0.96f, 2),
                rectPanel("Panel 4", 0.515f, 0.515f, 0.96f, 0.96f, 3)
            )
        },
        MangaTemplate("f3", "Large + 3 Small", "Four", "Hero panel + 3 beat panels") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.96f, 0.52f, 0),
                rectPanel("Panel 2", 0.04f, 0.55f, 0.33f, 0.96f, 1),
                rectPanel("Panel 3", 0.355f, 0.55f, 0.645f, 0.96f, 2),
                rectPanel("Panel 4", 0.67f, 0.55f, 0.96f, 0.96f, 3)
            )
        },
        MangaTemplate("f4", "Asymmetrical 4", "Four", "Editorial shonen flow") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.60f, 0.38f, 0),
                rectPanel("Panel 2", 0.63f, 0.04f, 0.96f, 0.38f, 1),
                rectPanel("Panel 3", 0.04f, 0.41f, 0.96f, 0.69f, 2),
                rectPanel("Panel 4", 0.04f, 0.72f, 0.96f, 0.96f, 3)
            )
        },

        // ─── FIVE PANEL (Signature Priority) ───
        MangaTemplate("fv1", "5 Standard", "Five", "Classic manga storytelling page") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.58f, 0.31f, 0),
                rectPanel("Panel 2", 0.61f, 0.04f, 0.96f, 0.31f, 1),
                rectPanel("Panel 3", 0.04f, 0.34f, 0.96f, 0.62f, 2),
                rectPanel("Panel 4", 0.04f, 0.65f, 0.485f, 0.96f, 3),
                rectPanel("Panel 5", 0.515f, 0.65f, 0.96f, 0.96f, 4)
            )
        },
        MangaTemplate("fv2", "Large Top + 4", "Five", "Establishing top + 2x2 beats") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.96f, 0.44f, 0),
                rectPanel("Panel 2", 0.04f, 0.47f, 0.485f, 0.70f, 1),
                rectPanel("Panel 3", 0.515f, 0.47f, 0.96f, 0.70f, 2),
                rectPanel("Panel 4", 0.04f, 0.73f, 0.485f, 0.96f, 3),
                rectPanel("Panel 5", 0.515f, 0.73f, 0.96f, 0.96f, 4)
            )
        },
        MangaTemplate("fv3", "2 Top / 2 Mid / 1 Bot", "Five", "Dialogue escalation page") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.485f, 0.32f, 0),
                rectPanel("Panel 2", 0.515f, 0.04f, 0.96f, 0.32f, 1),
                rectPanel("Panel 3", 0.04f, 0.35f, 0.485f, 0.63f, 2),
                rectPanel("Panel 4", 0.515f, 0.35f, 0.96f, 0.63f, 3),
                rectPanel("Panel 5", 0.04f, 0.66f, 0.96f, 0.96f, 4)
            )
        },
        MangaTemplate("fv4", "Large Left + Stack", "Five", "Tall portrait + 4 reaction beats") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.54f, 0.96f, 0),
                rectPanel("Panel 2", 0.57f, 0.04f, 0.96f, 0.25f, 1),
                rectPanel("Panel 3", 0.57f, 0.275f, 0.96f, 0.485f, 2),
                rectPanel("Panel 4", 0.57f, 0.51f, 0.96f, 0.72f, 3),
                rectPanel("Panel 5", 0.57f, 0.745f, 0.96f, 0.96f, 4)
            )
        },
        MangaTemplate("fv5", "Dynamic Diagonal 5", "Five", "High-energy battle choreography") {
            listOf(
                polyPanel("Panel 1", listOf(0.04f to 0.04f, 0.62f to 0.04f, 0.54f to 0.32f, 0.04f to 0.36f), 0),
                polyPanel("Panel 2", listOf(0.65f to 0.04f, 0.96f to 0.04f, 0.96f to 0.29f, 0.57f to 0.315f), 1),
                polyPanel("Panel 3", listOf(0.04f to 0.39f, 0.96f to 0.32f, 0.96f to 0.60f, 0.04f to 0.67f), 2),
                polyPanel("Panel 4", listOf(0.04f to 0.70f, 0.48f to 0.665f, 0.43f to 0.96f, 0.04f to 0.96f), 3),
                polyPanel("Panel 5", listOf(0.51f to 0.66f, 0.96f to 0.63f, 0.96f to 0.96f, 0.46f to 0.96f), 4)
            )
        },

        // ─── SIX PANEL ───
        MangaTemplate("sx1", "Six Equal", "Six", "Balanced 2x3 grid") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.485f, 0.32f, 0),
                rectPanel("Panel 2", 0.515f, 0.04f, 0.96f, 0.32f, 1),
                rectPanel("Panel 3", 0.04f, 0.35f, 0.485f, 0.65f, 2),
                rectPanel("Panel 4", 0.515f, 0.35f, 0.96f, 0.65f, 3),
                rectPanel("Panel 5", 0.04f, 0.68f, 0.485f, 0.96f, 4),
                rectPanel("Panel 6", 0.515f, 0.68f, 0.96f, 0.96f, 5)
            )
        },
        MangaTemplate("sx2", "Large + 5 Small", "Six", "Hero center reveal + 5 beats") {
            listOf(
                rectPanel("Panel 1", 0.04f, 0.04f, 0.33f, 0.32f, 0),
                rectPanel("Panel 2", 0.355f, 0.04f, 0.645f, 0.32f, 1),
                rectPanel("Panel 3", 0.67f, 0.04f, 0.96f, 0.32f, 2),
                rectPanel("Panel 4", 0.04f, 0.35f, 0.96f, 0.68f, 3),
                rectPanel("Panel 5", 0.04f, 0.71f, 0.485f, 0.96f, 4),
                rectPanel("Panel 6", 0.515f, 0.71f, 0.96f, 0.96f, 5)
            )
        },
        MangaTemplate("sx3", "Dynamic 6", "Six", "Angled rapid-cut sequence") {
            listOf(
                polyPanel("Panel 1", listOf(0.04f to 0.04f, 0.52f to 0.04f, 0.46f to 0.30f, 0.04f to 0.33f), 0),
                polyPanel("Panel 2", listOf(0.55f to 0.04f, 0.96f to 0.04f, 0.96f to 0.27f, 0.49f to 0.295f), 1),
                polyPanel("Panel 3", listOf(0.04f to 0.36f, 0.42f to 0.33f, 0.38f to 0.63f, 0.04f to 0.66f), 2),
                polyPanel("Panel 4", listOf(0.45f to 0.325f, 0.96f to 0.30f, 0.96f to 0.60f, 0.41f to 0.625f), 3),
                polyPanel("Panel 5", listOf(0.04f to 0.69f, 0.58f to 0.65f, 0.53f to 0.96f, 0.04f to 0.96f), 4),
                polyPanel("Panel 6", listOf(0.61f to 0.645f, 0.96f to 0.63f, 0.96f to 0.96f, 0.56f to 0.96f), 5)
            )
        },

        // ─── SPECIAL ───
        MangaTemplate("sp1", "Splash Spread", "Special", "Full bleed borderless climax") {
            listOf(rectPanel("Splash Panel", 0.02f, 0.02f, 0.98f, 0.98f, 0, border = 4f))
        },
        MangaTemplate("sp2", "Webtoon Scroll", "Special", "Spaced vertical mobile rhythm") {
            listOf(
                rectPanel("Panel 1", 0.08f, 0.04f, 0.92f, 0.29f, 0),
                rectPanel("Panel 2", 0.14f, 0.37f, 0.86f, 0.62f, 1),
                rectPanel("Panel 3", 0.06f, 0.70f, 0.94f, 0.95f, 2)
            )
        }
    )

    val groups = listOf("Single", "Two", "Three", "Four", "Five", "Six", "Special")
}
