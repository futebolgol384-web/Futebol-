package com.example.data

import com.example.model.*
import kotlin.random.Random

object WorldDatabaseGenerator {

    private val skinTones = listOf(0xFFF5CBA7, 0xFFE0AC69, 0xFFC68642, 0xFF8D5524, 0xFFFAD7A0)
    private val hairColors = listOf(0xFF1A1614, 0xFF4A3122, 0xFFB98B48, 0xFF111827, 0xFF6B3A26)
    private val bootColors = listOf(0xFFB4F82D, 0xFF22D3EE, 0xFFEF4444, 0xFFFACC15, 0xFFFFFFFF)

    private val firstNamesBr = listOf("Gabriel", "Lucas", "Mateus", "Pedro", "Rafael", "Vinícius", "Cauã", "Enzo", "Thiago", "Bruno", "Felipe", "Gustavo", "Murilo", "Danilo", "Luan", "Igor")
    private val lastNamesBr = listOf("Silva", "Santos", "Oliveira", "Souza", "Costa", "Pereira", "Almeida", "Ribeiro", "Carvalho", "Mendes", "Barbosa", "Cardoso", "Rocha", "Ferreira")

    private val firstNamesEn = listOf("Harry", "Jack", "Oliver", "Liam", "Noah", "Ethan", "Mason", "Declan", "Jude", "Cole", "Marcus", "Owen", "Callum", "Alfie")
    private val lastNamesEn = listOf("Walker", "Reed", "Bennett", "Ward", "Fletcher", "Brooks", "Shaw", "Hayes", "Palmer", "Sterling", "Clarke", "Barker")

    private val firstNamesEu = listOf("Luka", "Mateo", "Hugo", "Marco", "Lorenzo", "Pablo", "Diego", "Álvaro", "Kylian", "Antoine", "Julian", "Nico", "Sandro", "Ferran")
    private val lastNamesEu = listOf("Moretti", "Vargas", "Navarro", "Rossi", "Fontana", "Alonso", "Molina", "Bianchi", "Laurent", "Gomez", "Keller", "Silva")

    fun generateWorldClubs(): List<Club> {
        val rng = Random(202607)
        val clubs = mutableListOf<Club>()

        // 1. Liga Atlântica (Brasil - 8 clubs)
        val brSpecs = listOf(
            ClubSpec("br_gua", "Atlético Guanabara", "GUA", "Brasil", 84, 0xFFE11D48, 0xFF0F172A, KitPattern.HOOPS, Formation.F433, "Maracanã Sul", "Rio de Janeiro", 78000, CrestShape.SHIELD, CrestSymbol.STAR),
            ClubSpec("br_rpa", "Real Paulista", "RPA", "Brasil", 83, 0xFF16A34A, 0xFFFFFFFF, KitPattern.SOLID, Formation.F4231, "Arena Verde", "São Paulo", 46000, CrestShape.CIRCLE, CrestSymbol.CROWN),
            ClubSpec("br_csu", "Cruzeiro do Sul", "CSU", "Brasil", 80, 0xFF2563EB, 0xFFFFFFFF, KitPattern.SASH, Formation.F442, "Estádio Celeste", "Belo Horizonte", 58000, CrestShape.SHIELD, CrestSymbol.STAR),
            ClubSpec("br_poa", "Porto Alegre FC", "POA", "Brasil", 79, 0xFF0284C7, 0xFF0F172A, KitPattern.VERTICAL_STRIPES, Formation.F433, "Arena Pampa", "Porto Alegre", 52000, CrestShape.CIRCLE, CrestSymbol.LION),
            ClubSpec("br_bah", "Bahia Sol EC", "BAH", "Brasil", 75, 0xFFF97316, 0xFF1E3A8A, KitPattern.VERTICAL_STRIPES, Formation.F4231, "Fonte Dourada", "Salvador", 44000, CrestShape.DIAMOND, CrestSymbol.WAVE),
            ClubSpec("br_min", "Mineiro Ouro", "MNO", "Brasil", 77, 0xFF111827, 0xFFFACC15, KitPattern.VERTICAL_STRIPES, Formation.F352, "Arena Dourada", "Belo Horizonte", 45000, CrestShape.SHIELD, CrestSymbol.EAGLE),
            ClubSpec("br_cur", "Pinheiros FC", "PIN", "Brasil", 73, 0xFF0D9488, 0xFFFFFFFF, KitPattern.SASH, Formation.F442, "Parque Sul", "Curitiba", 36000, CrestShape.CIRCLE, CrestSymbol.BOLT),
            ClubSpec("br_rec", "Recife Coral", "REC", "Brasil", 71, 0xFFDC2626, 0xFFFACC15, KitPattern.HOOPS, Formation.F532, "Ilha do Sol", "Recife", 32000, CrestShape.DIAMOND, CrestSymbol.LION)
        )
        brSpecs.forEach { clubs.add(buildClub(it, "liga_atlantica", rng)) }

        // 2. Premier Albion (Inglaterra - 8 clubs)
        val enSpecs = listOf(
            ClubSpec("en_roy", "London Royals", "LDN", "Inglaterra", 86, 0xFFDC2626, 0xFFFFFFFF, KitPattern.SOLID, Formation.F433, "Royal Crown Park", "Londres", 62000, CrestShape.SHIELD, CrestSymbol.CROWN),
            ClubSpec("en_mci", "Manchester Iron", "MNI", "Inglaterra", 88, 0xFF38BDF8, 0xFFFFFFFF, KitPattern.SOLID, Formation.F4231, "Skyline Arena", "Manchester", 55000, CrestShape.CIRCLE, CrestSymbol.EAGLE),
            ClubSpec("en_mer", "Mersey Red", "MRY", "Inglaterra", 86, 0xFFB91C1C, 0xFFFACC15, KitPattern.SOLID, Formation.F433, "Red Dock Stadium", "Liverpool", 61000, CrestShape.SHIELD, CrestSymbol.EAGLE),
            ClubSpec("en_che", "Chelsea Blue", "CHB", "Inglaterra", 83, 0xFF1D4ED8, 0xFFFFFFFF, KitPattern.SOLID, Formation.F4231, "Westbridge Park", "Londres", 42000, CrestShape.CIRCLE, CrestSymbol.LION),
            ClubSpec("en_spu", "Northbridge FC", "NBG", "Inglaterra", 81, 0xFFF8FAFC, 0xFF1E293B, KitPattern.SASH, Formation.F343, "North Bowl", "Londres", 60000, CrestShape.SHIELD, CrestSymbol.BOLT),
            ClubSpec("en_vil", "Midlands Villa", "MVL", "Inglaterra", 79, 0xFF7F1D1D, 0xFF60A5FA, KitPattern.SOLID, Formation.F442, "Midlands Park", "Birmingham", 42000, CrestShape.SHIELD, CrestSymbol.LION),
            ClubSpec("en_tyn", "Tyne Magpies", "TYN", "Inglaterra", 78, 0xFF0F172A, 0xFFFFFFFF, KitPattern.VERTICAL_STRIPES, Formation.F433, "Northgate Park", "Newcastle", 52000, CrestShape.DIAMOND, CrestSymbol.STAR),
            ClubSpec("en_yor", "Yorkshire Utd", "YOR", "Inglaterra", 72, 0xFFFACC15, 0xFF1D4ED8, KitPattern.SOLID, Formation.F442, "Valley Ground", "Leeds", 37000, CrestShape.CIRCLE, CrestSymbol.STAR)
        )
        enSpecs.forEach { clubs.add(buildClub(it, "premier_albion", rng)) }

        // 3. Liga Ibérica (Espanha - 6 clubs)
        val esSpecs = listOf(
            ClubSpec("es_rma", "Real Madriza", "RMD", "Espanha", 90, 0xFFF8FAFC, 0xFFFACC15, KitPattern.SOLID, Formation.F433, "Estádio Galáxia", "Madri", 81000, CrestShape.CIRCLE, CrestSymbol.CROWN),
            ClubSpec("es_cat", "Catalunya Blau", "CAT", "Espanha", 87, 0xFF1D4ED8, 0xFFDC2626, KitPattern.VERTICAL_STRIPES, Formation.F433, "Camp Nova", "Barcelona", 92000, CrestShape.SHIELD, CrestSymbol.STAR),
            ClubSpec("es_atm", "Atlético Castela", "ACS", "Espanha", 84, 0xFFDC2626, 0xFFFFFFFF, KitPattern.VERTICAL_STRIPES, Formation.F532, "Metrópole Sul", "Madri", 68000, CrestShape.SHIELD, CrestSymbol.EAGLE),
            ClubSpec("es_sev", "Sevilla Sol", "SEV", "Espanha", 79, 0xFFFFFFFF, 0xFFDC2626, KitPattern.SASH, Formation.F4231, "Arena Andaluz", "Sevilha", 44000, CrestShape.DIAMOND, CrestSymbol.BOLT),
            ClubSpec("es_val", "Valência Turia", "VAL", "Espanha", 77, 0xFFF97316, 0xFF0F172A, KitPattern.SOLID, Formation.F442, "Mestalla Sul", "Valência", 49000, CrestShape.SHIELD, CrestSymbol.LION),
            ClubSpec("es_bil", "Bilbao Leões", "BIL", "Espanha", 78, 0xFFB91C1C, 0xFFFFFFFF, KitPattern.VERTICAL_STRIPES, Formation.F4231, "San Norte", "Bilbao", 53000, CrestShape.SHIELD, CrestSymbol.LION)
        )
        esSpecs.forEach { clubs.add(buildClub(it, "liga_iberica", rng)) }

        // 4. Calcio d'Oro (Itália - 6 clubs)
        val itSpecs = listOf(
            ClubSpec("it_mil", "Milano Rossonera", "MIL", "Itália", 85, 0xFFDC2626, 0xFF0F172A, KitPattern.VERTICAL_STRIPES, Formation.F4231, "San Piazza", "Milão", 75000, CrestShape.SHIELD, CrestSymbol.STAR),
            ClubSpec("it_int", "Inter Nord", "INT", "Itália", 86, 0xFF1E40AF, 0xFF0F172A, KitPattern.VERTICAL_STRIPES, Formation.F352, "Arena Nord", "Milão", 75000, CrestShape.CIRCLE, CrestSymbol.CROWN),
            ClubSpec("it_tor", "Torino Bianca", "TOR", "Itália", 83, 0xFFF8FAFC, 0xFF111827, KitPattern.VERTICAL_STRIPES, Formation.F343, "Stadio Alpi", "Turim", 41000, CrestShape.SHIELD, CrestSymbol.LION),
            ClubSpec("it_rom", "Roma Imperiale", "ROM", "Itália", 81, 0xFF991B1B, 0xFFFACC15, KitPattern.SOLID, Formation.F352, "Coliseu Arena", "Roma", 70000, CrestShape.SHIELD, CrestSymbol.EAGLE),
            ClubSpec("it_nap", "Napoli Azzurra", "NAP", "Itália", 82, 0xFF0EA5E9, 0xFFFFFFFF, KitPattern.SOLID, Formation.F433, "Stadio Vesúvio", "Nápoles", 54000, CrestShape.CIRCLE, CrestSymbol.WAVE),
            ClubSpec("it_fir", "Firenze Viola", "FIR", "Itália", 77, 0xFF7E22CE, 0xFFFFFFFF, KitPattern.SASH, Formation.F4231, "Arena Toscana", "Florença", 43000, CrestShape.DIAMOND, CrestSymbol.CROWN)
        )
        itSpecs.forEach { clubs.add(buildClub(it, "calcio_doro", rng)) }

        // 5. Seleções Nacionais (16 National Teams)
        val natSpecs = listOf(
            ClubSpec("nat_bra", "Brasil", "BRA", "Brasil", 88, 0xFFFACC15, 0xFF16A34A, KitPattern.SOLID, Formation.F433, "Estádio Nacional", "Brasília", 72000, CrestShape.SHIELD, CrestSymbol.STAR, true),
            ClubSpec("nat_arg", "Argentina", "ARG", "Argentina", 88, 0xFF38BDF8, 0xFFFFFFFF, KitPattern.VERTICAL_STRIPES, Formation.F433, "Monumental Sul", "Buenos Aires", 83000, CrestShape.SHIELD, CrestSymbol.CROWN, true),
            ClubSpec("nat_fra", "França", "FRA", "França", 89, 0xFF1D4ED8, 0xFFFFFFFF, KitPattern.SOLID, Formation.F4231, "Stade Lumière", "Paris", 80000, CrestShape.SHIELD, CrestSymbol.EAGLE, true),
            ClubSpec("nat_eng", "Inglaterra", "ENG", "Inglaterra", 86, 0xFFF8FAFC, 0xFF1E3A8A, KitPattern.SOLID, Formation.F4231, "New Wembley", "Londres", 90000, CrestShape.SHIELD, CrestSymbol.LION, true),
            ClubSpec("nat_esp", "Espanha", "ESP", "Espanha", 87, 0xFFDC2626, 0xFFFACC15, KitPattern.SOLID, Formation.F433, "Arena Roja", "Madri", 75000, CrestShape.SHIELD, CrestSymbol.CROWN, true),
            ClubSpec("nat_ger", "Alemanha", "GER", "Alemanha", 85, 0xFFFFFFFF, 0xFF0F172A, KitPattern.SASH, Formation.F4231, "Olympia Arena", "Berlim", 74000, CrestShape.CIRCLE, CrestSymbol.EAGLE, true),
            ClubSpec("nat_por", "Portugal", "POR", "Portugal", 85, 0xFFB91C1C, 0xFF15803D, KitPattern.SOLID, Formation.F433, "Estádio Atlântico", "Lisboa", 65000, CrestShape.SHIELD, CrestSymbol.STAR, true),
            ClubSpec("nat_ita", "Itália", "ITA", "Itália", 84, 0xFF2563EB, 0xFFFFFFFF, KitPattern.SOLID, Formation.F352, "Stadio Azzurro", "Roma", 70000, CrestShape.SHIELD, CrestSymbol.STAR, true),
            ClubSpec("nat_ned", "Holanda", "NED", "Holanda", 84, 0xFFF97316, 0xFFFFFFFF, KitPattern.SOLID, Formation.F433, "Arena Oranje", "Amsterdã", 55000, CrestShape.CIRCLE, CrestSymbol.LION, true),
            ClubSpec("nat_uru", "Uruguai", "URU", "Uruguai", 83, 0xFF38BDF8, 0xFF0F172A, KitPattern.SOLID, Formation.F442, "Centenário Sul", "Montevidéu", 60000, CrestShape.SHIELD, CrestSymbol.STAR, true),
            ClubSpec("nat_col", "Colômbia", "COL", "Colômbia", 82, 0xFFFACC15, 0xFF1E3A8A, KitPattern.HOOPS, Formation.F4231, "Arena Caribe", "Barranquilla", 46000, CrestShape.CIRCLE, CrestSymbol.EAGLE, true),
            ClubSpec("nat_bel", "Bélgica", "BEL", "Bélgica", 83, 0xFFB91C1C, 0xFFFACC15, KitPattern.SOLID, Formation.F343, "Estádio Real", "Bruxelas", 50000, CrestShape.SHIELD, CrestSymbol.CROWN, true),
            ClubSpec("nat_cro", "Croácia", "CRO", "Croácia", 82, 0xFFEF4444, 0xFFFFFFFF, KitPattern.HOOPS, Formation.F433, "Arena Adriática", "Zagreb", 35000, CrestShape.SHIELD, CrestSymbol.CROWN, true),
            ClubSpec("nat_jpn", "Japão", "JPN", "Japão", 80, 0xFF1D4ED8, 0xFFFFFFFF, KitPattern.SASH, Formation.F4231, "Tokyo Dome", "Tóquio", 68000, CrestShape.CIRCLE, CrestSymbol.BOLT, true),
            ClubSpec("nat_mex", "México", "MEX", "México", 79, 0xFF15803D, 0xFFDC2626, KitPattern.SOLID, Formation.F433, "Azteca Sul", "Cidade do México", 87000, CrestShape.SHIELD, CrestSymbol.EAGLE, true),
            ClubSpec("nat_usa", "Estados Unidos", "USA", "Estados Unidos", 79, 0xFFF8FAFC, 0xFF1D4ED8, KitPattern.SASH, Formation.F433, "Liberty Bowl", "Nova York", 68000, CrestShape.SHIELD, CrestSymbol.STAR, true)
        )
        natSpecs.forEach { clubs.add(buildClub(it, "nations_cup", rng)) }

        return clubs
    }

    fun generateTransferMarketPool(count: Int = 45): List<PlayerProfile> {
        val rng = Random(99123)
        val roles = PositionRole.entries
        val countries = listOf("Brasil", "Argentina", "Inglaterra", "Espanha", "França", "Itália", "Portugal", "Alemanha")
        return (1..count).map { idx ->
            val role = roles[idx % roles.size]
            val tier = when {
                idx % 9 == 0 -> 85 + rng.nextInt(5)
                idx % 3 == 0 -> 77 + rng.nextInt(7)
                else -> 67 + rng.nextInt(9)
            }
            val age = if (idx % 4 == 0) 18 + rng.nextInt(4) else 22 + rng.nextInt(9)
            val country = countries[idx % countries.size]
            createPlayer(
                id = "mkt_$idx",
                role = role,
                targetOvr = tier,
                age = age,
                country = country,
                shirtNumber = (idx % 30) + 1,
                rng = rng
            )
        }
    }

    private data class ClubSpec(
        val id: String,
        val name: String,
        val shortName: String,
        val country: String,
        val reputation: Int,
        val primary: Long,
        val secondary: Long,
        val pattern: KitPattern,
        val formation: Formation,
        val stadiumName: String,
        val city: String,
        val capacity: Int,
        val crestShape: CrestShape,
        val crestSymbol: CrestSymbol,
        val isNational: Boolean = false
    )

    private fun buildClub(spec: ClubSpec, leagueId: String, rng: Random): Club {
        val turfVariants = listOf(
            0xFF6BA82B to 0xFF5D9822,
            0xFF65A328 to 0xFF57921F,
            0xFF70AD30 to 0xFF619C25
        )
        val (turfL, turfD) = turfVariants[rng.nextInt(turfVariants.size)]

        val squad = mutableListOf<PlayerProfile>()
        val usedNums = mutableSetOf<Int>()
        // 11 starters matching club formation
        spec.formation.slots.forEachIndexed { idx, slot ->
            val shirt = pickShirtNumber(slot.role, usedNums)
            val ovr = (spec.reputation - 4 + rng.nextInt(9)).coerceIn(60, 94)
            squad.add(
                createPlayer(
                    id = "${spec.id}_p$idx",
                    role = slot.role,
                    targetOvr = ovr,
                    age = 20 + rng.nextInt(12),
                    country = spec.country,
                    shirtNumber = shirt,
                    rng = rng
                )
            )
        }
        // 5 bench players covering GK, DEF, MID, ATT
        val benchRoles = listOf(PositionRole.GK, PositionRole.CB, PositionRole.CM, PositionRole.LW, PositionRole.ST)
        benchRoles.forEachIndexed { idx, r ->
            val shirt = pickShirtNumber(r, usedNums)
            val ovr = (spec.reputation - 8 + rng.nextInt(7)).coerceIn(58, 86)
            squad.add(
                createPlayer(
                    id = "${spec.id}_sub$idx",
                    role = r,
                    targetOvr = ovr,
                    age = 19 + rng.nextInt(13),
                    country = spec.country,
                    shirtNumber = shirt,
                    rng = rng
                )
            )
        }

        val homeKit = KitDesign(
            primaryArgb = spec.primary,
            secondaryArgb = spec.secondary,
            shortsArgb = if (spec.primary == 0xFFF8FAFC || spec.primary == 0xFFFFFFFF) spec.secondary else 0xFF0F172A,
            socksArgb = spec.primary,
            pattern = spec.pattern
        )
        val awayKit = KitDesign(
            primaryArgb = spec.secondary,
            secondaryArgb = spec.primary,
            shortsArgb = 0xFF1E293B,
            socksArgb = spec.secondary,
            pattern = KitPattern.SOLID
        )

        val stadiumSurfaces = listOf(
            PitchSurface.FIELD_4,
            PitchSurface.FIELD_1,
            PitchSurface.FIELD_2,
            PitchSurface.FIELD_3,
            PitchSurface.FIELD_5
        )
        val assignedSurface = stadiumSurfaces[(spec.id.hashCode().let { if (it < 0) -it else it }) % stadiumSurfaces.size]

        return Club(
            id = spec.id,
            name = spec.name,
            shortName = spec.shortName,
            leagueId = leagueId,
            country = spec.country,
            isNationalTeam = spec.isNational,
            crest = CrestDesign(
                shape = spec.crestShape,
                primaryArgb = spec.primary,
                secondaryArgb = spec.secondary,
                accentArgb = 0xFFFACC15,
                symbol = spec.crestSymbol
            ),
            homeKit = homeKit,
            awayKit = awayKit,
            formation = spec.formation,
            mentality = TacticalMentality.BALANCED,
            stadium = Stadium(
                id = "st_${spec.id}",
                name = spec.stadiumName,
                city = spec.city,
                capacity = spec.capacity,
                turfTintLightArgb = turfL,
                turfTintDarkArgb = turfD,
                surface = assignedSurface
            ),
            budget = (spec.reputation - 55).coerceAtLeast(5) * 2_400_000L,
            reputation = spec.reputation,
            squad = squad
        )
    }

    fun createPlayer(
        id: String,
        role: PositionRole,
        targetOvr: Int,
        age: Int,
        country: String,
        shirtNumber: Int,
        rng: Random = Random.Default,
        customName: String? = null
    ): PlayerProfile {
        val name = customName ?: generateName(country, rng)
        fun stat(bias: Int): Int = (targetOvr + bias + rng.nextInt(-5, 6)).coerceIn(42, 97)

        val pace = stat(if (role in listOf(PositionRole.LW, PositionRole.RW, PositionRole.LB, PositionRole.RB)) 7 else if (role == PositionRole.GK) -14 else 0)
        val accel = stat(if (role in listOf(PositionRole.LW, PositionRole.RW, PositionRole.ST)) 6 else -2)
        val passing = stat(if (role in listOf(PositionRole.CM, PositionRole.CAM, PositionRole.CDM)) 8 else -3)
        val shooting = stat(if (role in listOf(PositionRole.ST, PositionRole.CAM, PositionRole.LW, PositionRole.RW)) 7 else if (role in listOf(PositionRole.CB, PositionRole.GK)) -18 else -6)
        val dribbling = stat(if (role in listOf(PositionRole.LW, PositionRole.RW, PositionRole.CAM)) 8 else if (role == PositionRole.CB) -14 else -2)
        val ballControl = stat(if (role != PositionRole.GK) 3 else -10)
        val defending = stat(if (role in listOf(PositionRole.CB, PositionRole.GK, PositionRole.CDM, PositionRole.LB, PositionRole.RB)) 9 else -22)
        val physical = stat(if (role in listOf(PositionRole.CB, PositionRole.CDM, PositionRole.ST)) 6 else -4)
        val stamina = stat(if (role in listOf(PositionRole.LB, PositionRole.RB, PositionRole.CM)) 8 else 0)
        val positioning = stat(4)
        val ovr = PlayerAttributes.computeOverall(role, pace, accel, passing, shooting, dribbling, ballControl, defending, physical, stamina, positioning)
        val potential = (ovr + (28 - age).coerceIn(0, 14) + rng.nextInt(0, 5)).coerceIn(ovr, 97)

        val value = (ovr * ovr * 380L * (if (age < 24) 13 else 10) / 10).toInt().coerceAtLeast(250_000)
        val wage = (value / 140).coerceIn(2_500, 260_000)

        return PlayerProfile(
            id = id,
            name = name,
            age = age,
            nationality = country,
            shirtNumber = shirtNumber,
            primaryRole = role,
            attributes = PlayerAttributes(
                overall = ovr,
                pace = pace,
                acceleration = accel,
                passing = passing,
                shooting = shooting,
                dribbling = dribbling,
                ballControl = ballControl,
                defending = defending,
                physical = physical,
                stamina = stamina,
                positioning = positioning,
                potential = potential
            ),
            appearance = AppearanceConfig(
                skinColorArgb = skinTones[rng.nextInt(skinTones.size)],
                hairColorArgb = hairColors[rng.nextInt(hairColors.size)],
                bootColorArgb = bootColors[rng.nextInt(bootColors.size)]
            ),
            salaryWeekly = wage,
            contractYears = 2 + rng.nextInt(4),
            marketValue = value
        )
    }

    private fun generateName(country: String, rng: Random): String {
        return when (country) {
            "Brasil", "Portugal" -> "${firstNamesBr[rng.nextInt(firstNamesBr.size)]} ${lastNamesBr[rng.nextInt(lastNamesBr.size)]}"
            "Inglaterra" -> "${firstNamesEn[rng.nextInt(firstNamesEn.size)]} ${lastNamesEn[rng.nextInt(lastNamesEn.size)]}"
            else -> "${firstNamesEu[rng.nextInt(firstNamesEu.size)]} ${lastNamesEu[rng.nextInt(lastNamesEu.size)]}"
        }
    }

    private fun pickShirtNumber(role: PositionRole, used: MutableSet<Int>): Int {
        val preferred = when (role) {
            PositionRole.GK -> listOf(1, 12, 23)
            PositionRole.RB -> listOf(2, 13, 22)
            PositionRole.LB -> listOf(3, 6, 15)
            PositionRole.CB -> listOf(4, 5, 14, 24)
            PositionRole.CDM -> listOf(5, 6, 16, 18)
            PositionRole.CM -> listOf(8, 17, 20, 21)
            PositionRole.CAM -> listOf(10, 11, 19)
            PositionRole.LW -> listOf(11, 7, 27)
            PositionRole.RW -> listOf(7, 17, 29)
            PositionRole.ST -> listOf(9, 19, 25, 99)
        }
        for (n in preferred) {
            if (used.add(n)) return n
        }
        for (n in 1..99) {
            if (used.add(n)) return n
        }
        return 30
    }
}
