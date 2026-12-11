package com.example.data.model

object IndiaLocations {
    val statesToDistricts: Map<String, List<String>> = linkedMapOf(
        "Andaman and Nicobar Islands" to listOf("Nicobar", "North and Middle Andaman", "South Andaman"),
        "Andhra Pradesh" to listOf(
            "Alluri Sitharama Raju", "Anakapalli", "Ananthapuramu", "Annamayya", "Bapatla", "Chittoor",
            "Dr. B.R. Ambedkar Konaseema", "East Godavari", "Eluru", "Guntur", "Kakinada", "Krishna",
            "Kurnool", "Nandyal", "NTR (Vijayawada)", "Palnadu", "Parvathipuram Manyam", "Prakasam",
            "Sri Potti Sriramulu Nellore", "Sri Sathya Sai", "Srikakulam", "Tirupati", "Visakhapatnam",
            "Vizianagaram", "West Godavari", "YSR Kadapa"
        ),
        "Arunachal Pradesh" to listOf(
            "Changlang", "East Kameng", "East Siang", "Itanagar Capital Complex", "Lohit", "Lower Subansiri",
            "Namsai", "Papum Pare", "Tawang", "Tirap", "Upper Siang", "West Kameng", "West Siang"
        ),
        "Assam" to listOf(
            "Barpeta", "Bongaigaon", "Cachar", "Darrang", "Dhemaji", "Dhubri", "Dibrugarh", "Goalpara",
            "Golaghat", "Hailakandi", "Jorhat", "Kamrup", "Kamrup Metropolitan (Guwahati)", "Karbi Anglong",
            "Karimganj", "Kokrajhar", "Lakhimpur", "Morigaon", "Nagaon", "Nalbari", "Sivasagar", "Sonitpur",
            "Tinsukia", "Udalguri"
        ),
        "Bihar" to listOf(
            "Araria", "Arwal", "Aurangabad", "Banka", "Begusarai", "Bhagalpur", "Bhojpur", "Buxar",
            "Darbhanga", "East Champaran", "Gaya", "Gopalganj", "Jamui", "Jehanabad", "Kaimur",
            "Katihar", "Khagaria", "Kishanganj", "Lakhisarai", "Madhepura", "Madhubani", "Munger",
            "Muzaffarpur", "Nalanda", "Nawada", "Patna", "Purnia", "Rohtas", "Saharsa", "Samastipur",
            "Saran", "Sheikhpura", "Sheohar", "Sitamarhi", "Siwan", "Supaul", "Vaishali", "West Champaran"
        ),
        "Chandigarh" to listOf("Chandigarh"),
        "Chhattisgarh" to listOf(
            "Balod", "Baloda Bazar", "Balrampur", "Bastar", "Bemetara", "Bijapur", "Bilaspur", "Dantewada",
            "Dhamtari", "Durg", "Gariaband", "Gaurela-Pendra-Marwahi", "Janjgir-Champa", "Jashpur",
            "Kabirdham", "Kanker", "Khairagarh", "Kondagaon", "Korba", "Korea", "Mahasamund",
            "Manendragarh", "Mohla-Manpur", "Mungeli", "Narayanpur", "Raigarh", "Raipur", "Rajnandgaon",
            "Sakti", "Sarangarh-Bilaigarh", "Sukma", "Surajpur", "Surguja"
        ),
        "Dadra and Nagar Haveli and Daman and Diu" to listOf("Dadra and Nagar Haveli", "Daman", "Diu"),
        "Delhi" to listOf(
            "Central Delhi", "East Delhi", "New Delhi", "North Delhi", "North East Delhi",
            "North West Delhi", "Shahdara", "South Delhi", "South East Delhi", "South West Delhi", "West Delhi"
        ),
        "Goa" to listOf("North Goa", "South Goa"),
        "Gujarat" to listOf(
            "Ahmedabad", "Amreli", "Anand", "Aravalli", "Banaskantha", "Bharuch", "Bhavnagar", "Botad",
            "Chhota Udaipur", "Dahod", "Dang", "Devbhoomi Dwarka", "Gandhinagar", "Gir Somnath", "Jamnagar",
            "Junagadh", "Kheda", "Kutch", "Mahisagar", "Mehsana", "Morbi", "Narmada", "Navsari",
            "Panchmahal", "Patan", "Porbandar", "Rajkot", "Sabarkantha", "Surat", "Surendranagar",
            "Tapi", "Vadodara", "Valsad"
        ),
        "Haryana" to listOf(
            "Ambala", "Bhiwani", "Charkhi Dadri", "Faridabad", "Fatehabad", "Gurugram", "Hisar", "Jhajjar",
            "Jind", "Kaithal", "Karnal", "Kurukshetra", "Mahendragarh", "Nuh", "Palwal", "Panchkula",
            "Panipat", "Rewari", "Rohtak", "Sirsa", "Sonipat", "Yamunanagar"
        ),
        "Himachal Pradesh" to listOf(
            "Bilaspur", "Chamba", "Hamirpur", "Kangra", "Kinnaur", "Kullu", "Lahaul and Spiti",
            "Mandi", "Shimla", "Sirmaur", "Solan", "Una"
        ),
        "Jammu and Kashmir" to listOf(
            "Anantnag", "Bandipora", "Baramulla", "Budgam", "Doda", "Ganderbal", "Jammu", "Kathua",
            "Kishtwar", "Kulgam", "Kupwara", "Poonch", "Pulwama", "Rajouri", "Ramban", "Reasi",
            "Samba", "Shopian", "Srinagar", "Udhampur"
        ),
        "Jharkhand" to listOf(
            "Bokaro", "Chatra", "Deoghar", "Dhanbad", "Dumka", "East Singhbhum (Jamshedpur)", "Garhwa",
            "Giridih", "Godda", "Gumla", "Hazaribagh", "Jamtara", "Khunti", "Koderma", "Latehar",
            "Lohardaga", "Pakur", "Palamu", "Ramgarh", "Ranchi", "Sahibganj", "Seraikela Kharsawan",
            "Simdega", "West Singhbhum"
        ),
        "Karnataka" to listOf(
            "Bagalkot", "Ballari", "Belagavi", "Bengaluru Rural", "Bengaluru Urban", "Bidar", "Chamarajanagar",
            "Chikkaballapur", "Chikkamagaluru", "Chitradurga", "Dakshina Kannada (Mangaluru)", "Davanagere",
            "Dharwad (Hubballi)", "Gadag", "Hassan", "Haveri", "Kalaburagi", "Kodagu", "Kolar", "Koppal",
            "Mandya", "Mysuru", "Raichur", "Ramanagara", "Shivamogga", "Tumakuru", "Udupi",
            "Uttara Kannada", "Vijayanagara", "Vijayapura", "Yadgir"
        ),
        "Kerala" to listOf(
            "Alappuzha", "Ernakulam (Kochi)", "Idukki", "Kannur", "Kasaragod", "Kollam", "Kottayam",
            "Kozhikode", "Malappuram", "Palakkad", "Pathanamthitta", "Thiruvananthapuram", "Thrissur", "Wayanad"
        ),
        "Ladakh" to listOf("Kargil", "Leh"),
        "Lakshadweep" to listOf("Lakshadweep"),
        "Madhya Pradesh" to listOf(
            "Agar Malwa", "Alirajpur", "Anuppur", "Ashoknagar", "Balaghat", "Barwani", "Betul", "Bhind",
            "Bhopal", "Burhanpur", "Chhatarpur", "Chhindwara", "Damoh", "Datia", "Dewas", "Dhar", "Dindori",
            "Guna", "Gwalior", "Harda", "Indore", "Jabalpur", "Jhabua", "Katni", "Khandwa", "Khargone",
            "Maihar", "Mandla", "Mandsaur", "Mauganj", "Morena", "Narmadapuram (Hoshangabad)", "Narsinghpur",
            "Neemuch", "Niwari", "Pandhurna", "Panna", "Raisen", "Rajgarh", "Ratlam", "Rewa", "Sagar",
            "Satna", "Sehore", "Seoni", "Shahdol", "Shajapur", "Sheopur", "Shivpuri", "Sidhi", "Singrauli",
            "Tikamgarh", "Ujjain", "Umaria", "Vidisha"
        ),
        "Maharashtra" to listOf(
            "Ahilyanagar (Ahmednagar)", "Akola", "Amravati", "Beed", "Bhandara", "Buldhana", "Chandrapur",
            "Chhatrapati Sambhajinagar", "Dharashiv (Osmanabad)", "Dhule", "Gadchiroli", "Gondia", "Hingoli",
            "Jalgaon", "Jalna", "Kolhapur", "Latur", "Mumbai City", "Mumbai Suburban", "Nagpur", "Nanded",
            "Nandurbar", "Nashik", "Palghar", "Parbhani", "Pune", "Raigad", "Ratnagiri", "Sangli",
            "Satara", "Sindhudurg", "Solapur", "Thane", "Wardha", "Washim", "Yavatmal"
        ),
        "Manipur" to listOf("Bishnupur", "Churachandpur", "Imphal East", "Imphal West", "Senapati", "Thoubal", "Ukhrul"),
        "Meghalaya" to listOf("East Garo Hills", "East Khasi Hills (Shillong)", "Ri-Bhoi", "West Garo Hills", "West Jaintia Hills"),
        "Mizoram" to listOf("Aizawl", "Champhai", "Kolasib", "Lawngtlai", "Lunglei", "Serchhip"),
        "Nagaland" to listOf("Dimapur", "Kohima", "Mokokchung", "Mon", "Tuensang", "Wokha", "Zunheboto"),
        "Odisha" to listOf(
            "Angul", "Balangir", "Balasore", "Bargarh", "Bhadrak", "Boudh", "Cuttack", "Deogarh",
            "Dhenkanal", "Gajapati", "Ganjam", "Jagatsinghpur", "Jajpur", "Jharsuguda", "Kalahandi",
            "Kandhamal", "Kendrapara", "Kendujhar", "Khordha (Bhubaneswar)", "Koraput", "Malkangiri",
            "Mayurbhanj", "Nabarangpur", "Nayagarh", "Nuapada", "Puri", "Rayagada", "Sambalpur",
            "Subarnapur", "Sundargarh (Rourkela)"
        ),
        "Puducherry" to listOf("Karaikal", "Mahe", "Puducherry", "Yanam"),
        "Punjab" to listOf(
            "Amritsar", "Barnala", "Bathinda", "Faridkot", "Fatehgarh Sahib", "Fazilka", "Ferozepur",
            "Gurdaspur", "Hoshiarpur", "Jalandhar", "Kapurthala", "Ludhiana", "Malerkotla", "Mansa",
            "Moga", "Mohali (SAS Nagar)", "Muktsar", "Pathankot", "Patiala", "Rupnagar", "Sangrur",
            "Shaheed Bhagat Singh Nagar", "Tarn Taran"
        ),
        "Rajasthan" to listOf(
            "Ajmer", "Alwar", "Anupgarh", "Balotra", "Banswara", "Baran", "Barmer", "Beawar", "Bharatpur",
            "Bhilwara", "Bikaner", "Bundi", "Chittorgarh", "Churu", "Dausa", "Deeg", "Dholpur",
            "Didwana-Kuchaman", "Dungarpur", "Ganganagar", "Gangapur City", "Hanumangarh", "Jaipur",
            "Jaisalmer", "Jalore", "Jhalawar", "Jhunjhunu", "Jodhpur", "Karauli", "Kekri", "Khairthal-Tijara",
            "Kota", "Kotputli-Behror", "Nagaur", "Neem Ka Thana", "Pali", "Phalodi", "Pratapgarh",
            "Rajsamand", "Salumbar", "Sanchore", "Sawai Madhopur", "Shahpura", "Sikar", "Sirohi",
            "Tonk", "Udaipur"
        ),
        "Sikkim" to listOf("Gangtok", "Gyalshing", "Mangan", "Namchi", "Pakyong", "Soreng"),
        "Tamil Nadu" to listOf(
            "Ariyalur", "Chengalpattu", "Chennai", "Coimbatore", "Cuddalore", "Dharmapuri", "Dindigul",
            "Erode", "Kallakurichi", "Kanchipuram", "Kanyakumari", "Karur", "Krishnagiri", "Madurai",
            "Mayiladuthurai", "Nagapattinam", "Namakkal", "Nilgiris", "Perambalur", "Pudukkottai",
            "Ramanathapuram", "Ranipet", "Salem", "Sivaganga", "Tenkasi", "Thanjavur", "Theni",
            "Thoothukudi", "Tiruchirappalli", "Tirunelveli", "Tirupathur", "Tiruppur", "Tiruvallur",
            "Tiruvannamalai", "Tiruvarur", "Vellore", "Viluppuram", "Virudhunagar"
        ),
        "Telangana" to listOf(
            "Adilabad", "Bhadradri Kothagudem", "Hanamkonda", "Hyderabad", "Jagtial", "Jangaon",
            "Kamareddy", "Karimnagar", "Khammam", "Mahabubabad", "Mahabubnagar", "Mancherial", "Medak",
            "Medchal-Malkajgiri", "Nalgonda", "Nirmal", "Nizamabad", "Peddapalli", "Rangareddy",
            "Sangareddy", "Siddipet", "Suryapet", "Vikarabad", "Wanaparthy", "Warangal", "Yadadri Bhuvanagiri"
        ),
        "Tripura" to listOf("Dhalai", "Gomati", "Khowai", "North Tripura", "Sepahijala", "South Tripura", "Unakoti", "West Tripura (Agartala)"),
        "Uttar Pradesh" to listOf(
            "Agra", "Aligarh", "Ambedkar Nagar", "Amethi", "Amroha", "Auraiya", "Ayodhya", "Azamgarh",
            "Baghpat", "Bahraich", "Ballia", "Balrampur", "Banda", "Barabanki", "Bareilly", "Basti",
            "Bhadohi", "Bijnor", "Budaun", "Bulandshahr", "Chandauli", "Chitrakoot", "Deoria", "Etah",
            "Etawah", "Farrukhabad", "Fatehpur", "Firozabad", "Gautam Buddha Nagar (Noida)", "Ghaziabad",
            "Ghazipur", "Gonda", "Gorakhpur", "Hamirpur", "Hapur", "Hardoi", "Hathras", "Jalaun",
            "Jaunpur", "Jhansi", "Kannauj", "Kanpur Dehat", "Kanpur Nagar", "Kasganj", "Kaushambi",
            "Kushinagar", "Lakhimpur Kheri", "Lalitpur", "Lucknow", "Maharajganj", "Mahoba", "Mainpuri",
            "Mathura", "Mau", "Meerut", "Mirzapur", "Moradabad", "Muzaffarnagar", "Pilibhit", "Pratapgarh",
            "Prayagraj", "Raebareli", "Rampur", "Saharanpur", "Sambhal", "Sant Kabir Nagar", "Shahjahanpur",
            "Shamli", "Shravasti", "Siddharthnagar", "Sitapur", "Sonbhadra", "Sultanpur", "Unnao", "Varanasi"
        ),
        "Uttarakhand" to listOf(
            "Almora", "Bageshwar", "Chamoli", "Champawat", "Dehradun", "Haridwar", "Nainital",
            "Pauri Garhwal", "Pithoragarh", "Rudraprayag", "Tehri Garhwal", "Udham Singh Nagar", "Uttarkashi"
        ),
        "West Bengal" to listOf(
            "Alipurduar", "Bankura", "Birbhum", "Cooch Behar", "Dakshin Dinajpur", "Darjeeling", "Hooghly",
            "Howrah", "Jalpaiguri", "Jhargram", "Kalimpong", "Kolkata", "Malda", "Murshidabad", "Nadia",
            "North 24 Parganas", "Paschim Bardhaman", "Paschim Medinipur", "Purba Bardhaman",
            "Purba Medinipur", "Purulia", "South 24 Parganas", "Uttar Dinajpur"
        )
    )

    val allStates: List<String> = statesToDistricts.keys.toList()

    fun districtsFor(state: String): List<String> {
        val exact = statesToDistricts[state]
        if (exact != null) return exact
        return statesToDistricts.entries.firstOrNull { it.key.equals(state.trim(), ignoreCase = true) }?.value.orEmpty()
    }

    private val stateAbbreviations: Map<String, String> = mapOf(
        "an" to "Andaman and Nicobar Islands",
        "ap" to "Andhra Pradesh",
        "ar" to "Arunachal Pradesh",
        "as" to "Assam",
        "br" to "Bihar",
        "ch" to "Chandigarh",
        "cg" to "Chhattisgarh",
        "ct" to "Chhattisgarh",
        "dn" to "Dadra and Nagar Haveli and Daman and Diu",
        "dd" to "Dadra and Nagar Haveli and Daman and Diu",
        "dl" to "Delhi",
        "ga" to "Goa",
        "gj" to "Gujarat",
        "hr" to "Haryana",
        "hp" to "Himachal Pradesh",
        "jk" to "Jammu and Kashmir",
        "jh" to "Jharkhand",
        "ka" to "Karnataka",
        "kl" to "Kerala",
        "la" to "Ladakh",
        "ld" to "Lakshadweep",
        "mp" to "Madhya Pradesh",
        "mh" to "Maharashtra",
        "mn" to "Manipur",
        "ml" to "Meghalaya",
        "mz" to "Mizoram",
        "nl" to "Nagaland",
        "od" to "Odisha",
        "or" to "Odisha",
        "py" to "Puducherry",
        "pb" to "Punjab",
        "rj" to "Rajasthan",
        "sk" to "Sikkim",
        "tn" to "Tamil Nadu",
        "ts" to "Telangana",
        "tg" to "Telangana",
        "tr" to "Tripura",
        "up" to "Uttar Pradesh",
        "uk" to "Uttarakhand",
        "ut" to "Uttarakhand",
        "wb" to "West Bengal"
    )

    /**
     * Matches geocoder state names or 2-letter codes (e.g., "NCT of Delhi", "Orissa", "MH", "Madhya Pradesh") to our canonical list.
     */
    fun matchState(rawAdminArea: String?): String {
        val cleaned = rawAdminArea?.trim().orEmpty()
        if (cleaned.isBlank()) return ""
        allStates.firstOrNull { it.equals(cleaned, ignoreCase = true) }?.let { return it }
        val lower = cleaned.lowercase()
        stateAbbreviations[lower]?.let { return it }
        return when {
            lower.contains("delhi") -> "Delhi"
            lower.contains("orissa") || lower.contains("odisha") -> "Odisha"
            lower.contains("pondicherry") || lower.contains("puducherry") -> "Puducherry"
            lower.contains("jammu") || lower.contains("kashmir") -> "Jammu and Kashmir"
            lower.contains("dadra") || lower.contains("daman") -> "Dadra and Nagar Haveli and Daman and Diu"
            lower.contains("andaman") -> "Andaman and Nicobar Islands"
            else -> allStates.firstOrNull {
                lower.contains(it.lowercase()) || it.lowercase().contains(lower)
            } ?: cleaned
        }
    }

    private val divisionMarkers = listOf(
        "division",
        "subdivision",
        "sub-division",
        "mandal",
        "commissionerate",
        "prabhag",
        "sambhag",
        "संभाग",
        "प्रभाग",
        "मंडल"
    )

    private val districtAliases: Map<String, String> = mapOf(
        "hoshangabad" to "Narmadapuram",
        "allahabad" to "Prayagraj",
        "faizabad" to "Ayodhya",
        "gurgaon" to "Gurugram",
        "mewat" to "Nuh",
        "bangalore" to "Bengaluru Urban",
        "bangalore urban" to "Bengaluru Urban",
        "bangalore rural" to "Bengaluru Rural",
        "mysore" to "Mysuru",
        "mangalore" to "Dakshina Kannada",
        "belgaum" to "Belagavi",
        "bellary" to "Ballari",
        "gulbarga" to "Kalaburagi",
        "shimoga" to "Shivamogga",
        "tumkur" to "Tumakuru",
        "aurangabad" to "Chhatrapati Sambhajinagar",
        "osmanabad" to "Dharashiv",
        "ahmednagar" to "Ahilyanagar",
        "calcutta" to "Kolkata",
        "trivandrum" to "Thiruvananthapuram",
        "cochin" to "Ernakulam",
        "baroda" to "Vadodara",
        "poona" to "Pune",
        "cawnpore" to "Kanpur Nagar",
        "benares" to "Varanasi",
        "banaras" to "Varanasi",
        "west nimar" to "Khargone",
        "east nimar" to "Khandwa",
        "sagar" to "Sagar"
    )

    fun isDivisionName(raw: String?): Boolean {
        val text = raw?.trim()?.lowercase().orEmpty()
        if (text.isBlank()) return false
        return divisionMarkers.any { marker -> text.contains(marker) }
    }

    private fun stripDistrictSuffix(raw: String): String {
        return raw.trim()
            .replace(Regex("\\b(district|dist\\.?|zila|zilla|जिला)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun matchKnownDistrict(candidate: String, knownDistricts: List<String>): String? {
        if (candidate.isBlank() || isDivisionName(candidate)) return null
        val cleaned = stripDistrictSuffix(candidate)
        if (cleaned.isBlank()) return null

        val lookupTerms = buildList {
            add(cleaned.lowercase())
            districtAliases[cleaned.lowercase()]?.let { add(it.lowercase()) }
        }

        // 1. Direct or parenthetical-part match against state's district list
        knownDistricts.firstOrNull { dist ->
            val primary = dist.substringBefore("(").trim().lowercase()
            val insideParens = dist.substringAfter("(", "").substringBefore(")").trim().lowercase()
            lookupTerms.any { term ->
                term == dist.lowercase() ||
                    term == primary ||
                    (insideParens.isNotBlank() && term == insideParens)
            }
        }?.let { return it }

        // 2. Token match when candidate contains extra words (e.g., "Neemuch Tehsil" or "Indore Urban")
        knownDistricts.firstOrNull { dist ->
            val primary = dist.substringBefore("(").trim().lowercase()
            lookupTerms.any { term ->
                term == primary ||
                    term.startsWith("$primary ") ||
                    term.endsWith(" $primary")
            }
        }?.let { return it }

        return null
    }

    /**
     * Resolves the actual Indian District from Android Geocoder fields while strictly filtering out
     * Revenue Divisions (such as "Ujjain Division", "Indore Division", "Bhopal Division", etc.)
     * which Android's `Address.subAdminArea` often returns in India.
     */
    fun resolveDistrictFromGeocoder(
        matchedState: String,
        subAdminAreas: List<String>,
        localities: List<String>,
        subLocalities: List<String> = emptyList(),
        addressLines: List<String> = emptyList()
    ): String {
        val knownDistricts = districtsFor(matchedState)
        val addressTokens = addressLines
            .flatMap { it.split(",") }
            .map { token ->
                token.trim()
                    .replace(Regex("\\b\\d{6}\\b"), "")
                    .trim()
            }
            .filter { token ->
                token.length >= 2 &&
                    !token.equals("India", ignoreCase = true) &&
                    !token.equals(matchedState, ignoreCase = true) &&
                    !isDivisionName(token)
            }

        // Priority 1: Exact match against known districts of the detected state
        // Check non-division subAdminAreas -> localities -> addressLine segments -> subLocalities
        if (knownDistricts.isNotEmpty()) {
            subAdminAreas.firstNotNullOfOrNull { matchKnownDistrict(it, knownDistricts) }?.let { return it }
            localities.firstNotNullOfOrNull { matchKnownDistrict(it, knownDistricts) }?.let { return it }
            addressTokens.firstNotNullOfOrNull { matchKnownDistrict(it, knownDistricts) }?.let { return it }
            subLocalities.firstNotNullOfOrNull { matchKnownDistrict(it, knownDistricts) }?.let { return it }
        }

        // Priority 2: First clean non-division subAdminArea (stripped of "District")
        subAdminAreas
            .filter { it.isNotBlank() && !isDivisionName(it) }
            .map { stripDistrictSuffix(it) }
            .firstOrNull { it.isNotBlank() }
            ?.let { return it }

        // Priority 3: First clean non-division locality (city/town) — NEVER return a "Division"!
        localities
            .filter { it.isNotBlank() && !isDivisionName(it) }
            .map { stripDistrictSuffix(it) }
            .firstOrNull { it.isNotBlank() }
            ?.let { return it }

        // Priority 4: Non-division subLocality fallback
        return subLocalities
            .filter { it.isNotBlank() && !isDivisionName(it) }
            .map { stripDistrictSuffix(it) }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }

    val standardFacilities: List<String> = listOf(
        "AC",
        "High-Speed Wi-Fi",
        "Power Backup",
        "RO Drinking Water",
        "Personal Desk Lamp",
        "Charging Socket",
        "CCTV Security",
        "Locker Facility",
        "Separate Washrooms",
        "Silent Zone",
        "Newspaper & Magazines",
        "Parking"
    )
}
