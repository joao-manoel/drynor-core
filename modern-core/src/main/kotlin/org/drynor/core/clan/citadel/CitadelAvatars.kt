package org.drynor.core.clan.citadel

import kotlinx.serialization.Serializable
import org.drynor.core.Utils
import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.formatNumber
import org.drynor.core.model.CitadelAvatar
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanCitadel

@Serializable
enum class CitadelAvatarHabitat(val grade: Int, val label: String, val citadelTier: Int, val buffSlots: Int, val cost: Map<CitadelResource, Long>) {
    BASIC(1, "basic", citadelTier = 1, buffSlots = 1, cost = mapOf(CitadelResource.TIMBER to 3_000L)),
    MEDIUM(2, "medium", citadelTier = 3, buffSlots = 2, cost = mapOf(CitadelResource.TIMBER to 30_000L, CitadelResource.PRECIOUS_BARS to 30_000L)),
    GRAND(3, "grand", citadelTier = 7, buffSlots = 3, cost = mapOf(CitadelResource.TIMBER to 30_000L, CitadelResource.PRECIOUS_BARS to 30_000L, CitadelResource.RATIONS to 30_000L)),
    ;

    fun costHundredths(resource: CitadelResource): Long = Utils.satMul(cost[resource] ?: 0L, CitadelResource.HUNDREDTHS_PER_UNIT)

    companion object {
        const val NONE = 0

        fun forGrade(grade: Int): CitadelAvatarHabitat? = entries.firstOrNull { it.grade == grade }
    }
}

@Serializable
enum class CitadelAvatarBuff(val id: Int, val label: String) {
    HEAL_OVER_TIME(1, "Heal over time"),
    FAMILIAR_FACES(2, "Familiar faces"),
    SKILL_PLOT(3, "Skill plot bonus"),
    SKILLING(4, "Skilling bonus"),
    RESURRECTION(5, "Random resurrection"),
    PROTECTOR(6, "Protector"),
    ;

    companion object {
        const val NONE = 0

        fun forId(id: Int): CitadelAvatarBuff? = entries.firstOrNull { it.id == id }
    }
}

@Serializable
enum class CitadelAvatarPart(val index: Int, val label: String, val required: Boolean = false) {
    HEAD(0, "Head", required = true),
    BODY(1, "Body", required = true),
    BASE(2, "Base", required = true),
    RIGHT_ARM(3, "Right arm"),
    RIGHT_FRILL(4, "Right frill"),
    RIGHT_LEG(5, "Right leg"),
    LEFT_ARM(6, "Left arm"),
    LEFT_FRILL(7, "Left frill"),
    LEFT_LEG(8, "Left leg"),
}

@Serializable
enum class CitadelAvatarElement(val id: Int, val label: String) {
    NONE(0, "None"),
    MAGIC(1, "Magic"),
    LAVA(3, "Lava"),
    WATER(4, "Water"),
    NATURE(5, "Nature"),
    ;

    companion object {
        val DEFAULT = MAGIC

        fun forId(id: Int): CitadelAvatarElement? = entries.firstOrNull { it.id == id }
    }
}

object CitadelAvatars {
    const val NO_PERMISSION = "Only clan admins can manage the clan avatar."
    const val NO_HABITAT = "Your clan has not built an avatar habitat."
    const val TOP_GRADE = "Your clan's avatar habitat is already grand."
    const val CANNOT_AFFORD = "Your clan's resource store doesn't hold enough to build that habitat."
    const val BAD_SLOT = "Your avatar habitat doesn't have that buff slot."
    const val DUPLICATE_BUFF = "Your clan avatar already has that buff."
    const val ALREADY_SUMMONED = "You already have your clan avatar with you."
    const val RECOVERING = "Your clan avatar is still recovering in its habitat."
    const val BAD_BUFF = "Your clan avatar doesn't have that buff."
    const val MISSING_PART = "Your clan avatar's head, body and base always need an element."
    const val CANNOT_GATHER = "Your clan's avatars can't gather that resource: your citadel has no skill plot that produces it."
    const val GATHER_LOCKED = "Your clan has locked the skill plot of the resource your clan avatar gathers."
    const val GATHER_CAP_REACHED = "Your clan's avatars have gathered all the resources they can this week."
    const val NOT_GATHERING = "Your clan's avatars are not gathering resources."

    private const val GATHERS_PER_BASIC_CAP = 180L
    private val GATHERABLE = CitadelResource.entries - CitadelResource.MINIONS

    fun habitat(citadel: ClanCitadel): CitadelAvatarHabitat? = citadel.avatar?.habitat?.let(CitadelAvatarHabitat::forGrade)

    fun next(citadel: ClanCitadel): CitadelAvatarHabitat? = CitadelAvatarHabitat.forGrade((citadel.avatar?.habitat ?: CitadelAvatarHabitat.NONE) + 1)

    fun buffs(citadel: ClanCitadel): List<CitadelAvatarBuff> {
        val slots = habitat(citadel)?.buffSlots ?: return emptyList()
        return citadel.avatar?.buffs.orEmpty().take(slots).mapNotNull(CitadelAvatarBuff::forId)
    }

    fun element(citadel: ClanCitadel, part: CitadelAvatarPart): CitadelAvatarElement {
        val element = citadel.avatar?.appearance?.getOrNull(part.index)?.let(CitadelAvatarElement::forId) ?: CitadelAvatarElement.DEFAULT
        return if (part.required && element == CitadelAvatarElement.NONE) CitadelAvatarElement.DEFAULT else element
    }

    fun appearance(citadel: ClanCitadel): Map<CitadelAvatarPart, CitadelAvatarElement> = CitadelAvatarPart.entries.associateWith { element(citadel, it) }

    fun slottedBuffs(citadel: ClanCitadel): List<CitadelAvatarBuff?> {
        val slots = habitat(citadel)?.buffSlots ?: 0
        return List(CitadelAvatar.BUFF_SLOTS) { slot -> if (slot < slots) citadel.avatar?.buffs?.getOrNull(slot)?.let(CitadelAvatarBuff::forId) else null }
    }

    fun gatherResource(citadel: ClanCitadel): CitadelResource? = citadel.avatar?.gatherResource?.let(CitadelResource::forId)

    fun gatherable(citadel: ClanCitadel): List<CitadelResource> = GATHERABLE.filter { producing(citadel, it) }

    fun gatherCapHundredths(citadel: ClanCitadel): Long {
        val grade = habitat(citadel)?.grade ?: return 0L
        return Utils.satMul(CitadelRules.storehouseCapHundredths(citadel.storehouse.tier), grade.toLong())
    }

    fun gatherHundredths(citadel: ClanCitadel): Long {
        val capUnits = CitadelRules.storehouseCapHundredths(citadel.storehouse.tier) / CitadelResource.HUNDREDTHS_PER_UNIT
        return CitadelRules.unitHundredths((capUnits + GATHERS_PER_BASIC_CAP / 2) / GATHERS_PER_BASIC_CAP)
    }

    fun gatheredHundredths(citadel: ClanCitadel): Long =
        citadel.avatar?.takeIf { it.gatherCycle == citadel.schedule.cycleId }?.gatheredHundredths ?: 0L

    fun remainingGatherHundredths(citadel: ClanCitadel): Long = (gatherCapHundredths(citadel) - gatheredHundredths(citadel)).coerceAtLeast(0L)

    fun gatherProgress(citadel: ClanCitadel): String {
        val resource = gatherResource(citadel) ?: return NOT_GATHERING
        val gathered = (gatheredHundredths(citadel) / CitadelResource.HUNDREDTHS_PER_UNIT).formatNumber()
        val cap = (gatherCapHundredths(citadel) / CitadelResource.HUNDREDTHS_PER_UNIT).formatNumber()
        return "Your clan's avatars have gathered $gathered / $cap ${resource.label} this week."
    }

    fun mayManage(clan: Clan, actor: String): Boolean = ClanRules.isMember(clan, actor) && ClanRules.isAdmin(ClanRules.rankOf(clan, actor))

    fun benefits(clan: Clan, username: String): Boolean {
        val member = clan.members[username] ?: return false
        if (CitadelRules.onProbation(member)) return false
        return CitadelRules.capped(clan, username, CitadelAvatarBuffs.CAPPED_CYCLES)
    }

    fun judgeBuild(clan: Clan?, actor: String, action: ClanAction.BuildAvatarHabitat): ClanDecision = decide(buildRefusal(clan, actor, action))

    fun build(clan: Clan?, actor: String, action: ClanAction.BuildAvatarHabitat): ClanDecision {
        val decision = judgeBuild(clan, actor, action)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        for (resource in action.habitat.cost.keys) CitadelRules.addToPool(clan, resource, -action.habitat.costHundredths(resource))
        val avatar = citadel.avatar ?: CitadelAvatar().also { citadel.avatar = it }
        avatar.habitat = action.habitat.grade
        citadel.planRevision++
        return decision
    }

    fun judgeRemove(clan: Clan?, actor: String): ClanDecision = decide(manageRefusal(clan, actor))

    fun remove(clan: Clan?, actor: String): ClanDecision {
        val decision = judgeRemove(clan, actor)
        if (decision.allowed && clan != null) clan.citadel.avatar = null
        return decision
    }

    fun judgeBuffs(clan: Clan?, actor: String, action: ClanAction.SetAvatarBuffs): ClanDecision = decide(buffRefusal(clan, actor, action))

    fun setBuffs(clan: Clan?, actor: String, action: ClanAction.SetAvatarBuffs): ClanDecision {
        val decision = judgeBuffs(clan, actor, action)
        val avatar = clan?.citadel?.avatar
        if (decision.allowed && avatar != null) avatar.buffs = MutableList(CitadelAvatar.BUFF_SLOTS) { action.buffs.getOrNull(it)?.id ?: CitadelAvatarBuff.NONE }
        return decision
    }

    fun judgeAppearance(clan: Clan?, actor: String, action: ClanAction.SetAvatarAppearance): ClanDecision = decide(appearanceRefusal(clan, actor, action))

    fun setAppearance(clan: Clan?, actor: String, action: ClanAction.SetAvatarAppearance): ClanDecision {
        val decision = judgeAppearance(clan, actor, action)
        val avatar = clan?.citadel?.avatar
        if (decision.allowed && avatar != null) {
            if (avatar.appearance.size < CitadelAvatar.PARTS) avatar.appearance = MutableList(CitadelAvatar.PARTS) { avatar.appearance.getOrElse(it) { CitadelAvatarElement.DEFAULT.id } }
            for ((part, element) in action.appearance) avatar.appearance[part.index] = element.id
        }
        return decision
    }

    fun judgeGatherResource(clan: Clan?, actor: String, action: ClanAction.SetAvatarGatherResource): ClanDecision = decide(gatherChoiceRefusal(clan, actor, action))

    fun setGatherResource(clan: Clan?, actor: String, action: ClanAction.SetAvatarGatherResource): ClanDecision {
        val decision = judgeGatherResource(clan, actor, action)
        val avatar = clan?.citadel?.avatar
        if (decision.allowed && avatar != null) avatar.gatherResource = action.resource?.id ?: CitadelAvatar.NOT_GATHERING
        return decision
    }

    fun judgeGather(clan: Clan?, actor: String, action: ClanAction.AvatarGather): ClanDecision {
        val admitted = admitGather(clan, actor, action)
        if (admitted !is ClanDecision.Allowed || clan == null) return admitted
        return gatherLimits(clan, action.resource)
    }

    fun gather(clan: Clan?, actor: String, action: ClanAction.AvatarGather, ledger: CitadelBatchLedger): ClanDecision {
        val admitted = admitGather(clan, actor, action)
        if (admitted !is ClanDecision.Allowed || clan == null) return admitted
        val citadel = clan.citadel
        if (!ledger.record(clan.name, actor, action.cycleId, action.batchSeq)) return ClanDecision.Contributed(remainingGatherHundredths(citadel))
        val limited = gatherLimits(clan, action.resource)
        if (limited !is ClanDecision.Allowed) return limited
        val avatar = citadel.avatar ?: return ClanDecision.Denied(NO_HABITAT)
        val room = minOf(action.hundredths, gatherHundredths(citadel), remainingGatherHundredths(citadel))
        val recipe = action.resource.recipe
        val accepted = if (recipe.isEmpty()) room else CitadelRules.unitHundredths(minOf(room / CitadelResource.HUNDREDTHS_PER_UNIT, CitadelRules.unitsHeld(clan, recipe)))
        if (accepted <= 0L) return ClanDecision.Denied(if (recipe.isEmpty()) GATHER_CAP_REACHED else CitadelRules.NO_INPUTS)
        for (input in recipe) CitadelRules.addToPool(clan, input, -accepted)
        if (avatar.gatherCycle != action.cycleId) {
            avatar.gatherCycle = action.cycleId
            avatar.gatheredHundredths = 0L
        }
        avatar.gatheredHundredths = Utils.satAdd(avatar.gatheredHundredths, accepted)
        CitadelRules.addToPool(clan, action.resource, accepted)
        CitadelRules.settleLocks(citadel)
        return ClanDecision.Contributed(remainingGatherHundredths(citadel))
    }

    fun summonRefusal(clan: Clan, actor: String, alreadySummoned: Boolean, recovering: Boolean, buff: CitadelAvatarBuff?): String? {
        if (!ClanRules.isMember(clan, actor)) return ClanRules.NOT_IN_CLAN
        if (!clan.citadel.founded) return ClanRules.NO_CITADEL
        if (habitat(clan.citadel) == null) return NO_HABITAT
        if (alreadySummoned) return ALREADY_SUMMONED
        if (recovering) return RECOVERING
        if (buff != null && buff !in buffs(clan.citadel)) return BAD_BUFF
        return null
    }

    private fun manageRefusal(clan: Clan?, actor: String): String? {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanRules.NOT_IN_CLAN
        if (!clan.citadel.founded) return ClanRules.NO_CITADEL
        if (!mayManage(clan, actor)) return NO_PERMISSION
        if (habitat(clan.citadel) == null) return NO_HABITAT
        return null
    }

    private fun buildRefusal(clan: Clan?, actor: String, action: ClanAction.BuildAvatarHabitat): String? {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanRules.NOT_IN_CLAN
        val citadel = clan.citadel
        if (!citadel.founded) return ClanRules.NO_CITADEL
        if (!mayManage(clan, actor)) return NO_PERMISSION
        val next = next(citadel) ?: return TOP_GRADE
        if (action.habitat != next) return "Your clan must build a ${next.label} habitat next."
        if (citadel.keep.tier < next.citadelTier) return "Your citadel must be tier ${next.citadelTier} to build a ${next.label} avatar habitat."
        if (action.expectedPlanRevision != citadel.planRevision) return CitadelRules.STALE_PLAN
        if (next.cost.keys.any { citadel.resources[it.index] < next.costHundredths(it) }) return CANNOT_AFFORD
        return null
    }

    private fun buffRefusal(clan: Clan?, actor: String, action: ClanAction.SetAvatarBuffs): String? {
        manageRefusal(clan, actor)?.let { return it }
        val slots = habitat(requireNotNull(clan).citadel)?.buffSlots ?: return NO_HABITAT
        if (action.buffs.withIndex().any { (slot, buff) -> buff != null && slot >= slots }) return BAD_SLOT
        val chosen = action.buffs.filterNotNull()
        if (chosen.size != chosen.toSet().size) return DUPLICATE_BUFF
        return null
    }

    private fun appearanceRefusal(clan: Clan?, actor: String, action: ClanAction.SetAvatarAppearance): String? {
        manageRefusal(clan, actor)?.let { return it }
        if (action.appearance.any { (part, element) -> part.required && element == CitadelAvatarElement.NONE }) return MISSING_PART
        return null
    }

    private fun gatherChoiceRefusal(clan: Clan?, actor: String, action: ClanAction.SetAvatarGatherResource): String? {
        manageRefusal(clan, actor)?.let { return it }
        val resource = action.resource ?: return null
        return if (resource in gatherable(requireNotNull(clan).citadel)) null else CANNOT_GATHER
    }

    private fun admitGather(clan: Clan?, actor: String, action: ClanAction.AvatarGather): ClanDecision {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        val member = clan.members[actor] ?: return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        val citadel = clan.citadel
        if (!citadel.founded) return ClanDecision.Denied(ClanRules.NO_CITADEL)
        if (habitat(citadel) == null) return ClanDecision.Denied(NO_HABITAT)
        if (action.cycleId != citadel.schedule.cycleId || action.resource != gatherResource(citadel)) return ClanDecision.Dropped
        if (CitadelRules.onProbation(member)) return ClanDecision.Denied(CitadelRules.PROBATION)
        if (action.hundredths <= 0L) return ClanDecision.Denied(CitadelRules.BAD_AMOUNT)
        return ClanDecision.Allowed
    }

    private fun gatherLimits(clan: Clan, resource: CitadelResource): ClanDecision {
        val citadel = clan.citadel
        if (resource !in gatherable(citadel)) return ClanDecision.Denied(CANNOT_GATHER)
        if (CitadelPlotLock.of(citadel, resource).locked) return ClanDecision.Denied(GATHER_LOCKED)
        if (remainingGatherHundredths(citadel) <= 0L) return ClanDecision.Denied(GATHER_CAP_REACHED)
        if (resource.recipe.isNotEmpty() && CitadelRules.unitsHeld(clan, resource.recipe) <= 0L) return ClanDecision.Denied(CitadelRules.NO_INPUTS)
        return ClanDecision.Allowed
    }

    private fun producing(citadel: ClanCitadel, resource: CitadelResource): Boolean =
        citadel.plots.any { it.type == resource.producer.id && it.tier >= resource.minPlotTier }

    private fun decide(refusal: String?): ClanDecision = refusal?.let { ClanDecision.Denied(it) } ?: ClanDecision.Allowed
}
