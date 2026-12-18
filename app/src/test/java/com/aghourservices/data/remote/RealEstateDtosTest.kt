package com.aghourservices.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Responses shaped like the backend's (docs/real-estate-api.md), decoded with the app's Json settings. */
class RealEstateDtosTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Test
    fun decodesTheSectionWithItsSubTypes() {
        val body = """
            {"data":[{"id":9,"name":"عقارات وأراضي","icon":"real_estate","position":9,"key":"real_estate","parent_id":null,"max_images":10,
              "sub_types":[{"id":10,"name":"شقة","icon":"flat","position":0,"key":"flat","parent_id":9,"max_images":10,"sub_types":[]}]},
             {"id":2,"name":"أجهزة منزلية","icon":"appliances","position":1}],
             "meta":{"page":1,"per_page":100,"total":2,"total_pages":1}}
        """
        val (section, appliances) = json.decodeFromString<ListResponse<ListingCategoryDto>>(body).data

        assertTrue(section.isRealEstate)
        assertEquals(10, section.maxImages)
        assertEquals(listOf("flat"), section.subTypes.map { it.key })
        assertEquals(9L, section.subTypes.single().parentId)
        assertFalse(appliances.isRealEstate)
        assertEquals(5, appliances.maxImages)
        assertTrue(appliances.subTypes.isEmpty())
    }

    @Test
    fun decodesTheCategoryForm() {
        val body = """
            {"data":{"category":{"id":10,"name":"شقة","key":"flat","parent_id":9,"max_images":10},
              "attributes":[
                {"key":"papers_status","type":"enum","label":"الورق","unit":null,"required":true,"sort_order":0,
                 "options":[{"value":"registered","label":"مسجل"},{"value":"possession","label":"حيازة"}],
                 "min":null,"max":null,"integer":null,"deal_type":null},
                {"key":"area_m2","type":"number","label":"المساحة","unit":"م²","required":true,"sort_order":0,
                 "options":null,"min":5.0,"max":100000.0,"integer":true,"deal_type":null},
                {"key":"deposit","type":"number","label":"التأمين","unit":"ج","required":false,"min":0.0,"max":10000000.0,"integer":true,"deal_type":"rent"},
                {"key":"view","type":"panorama","label":"جديد"}],
              "real_estate":true,
              "deal_types":[{"value":"sale","label":"البيع"},{"value":"rent","label":"الإيجار"}],
              "rent_periods":[{"value":"monthly","label":"شهري"}],
              "advertiser_types":[{"value":"owner","label":"المالك"},{"value":"broker","label":"سمسار"}],
              "price_units":{"sale":[{"value":"total","label":"إجمالي"},{"value":"per_m2","label":"المتر"}],
                             "rent":[{"value":"per_month","label":"الشهر"}]},
              "listing_days":60}}
        """
        val form = json.decodeFromString<ItemResponse<CategoryFormDto>>(body).data

        assertTrue(form.realEstate)
        assertEquals(60, form.listingDays)
        val (papers, area, deposit, unknown) = form.attributes
        assertEquals(AttributeType.ENUM, papers.typeEnum)
        assertEquals("حيازة", papers.options!!.last().label)
        assertEquals(AttributeType.NUMBER, area.typeEnum)
        assertEquals(true, area.integer)
        assertEquals(5.0, area.min!!, 0.0)
        assertTrue(deposit.appliesTo(DealType.RENT))
        assertFalse(deposit.appliesTo(DealType.SALE))
        assertTrue(area.appliesTo(DealType.SALE))
        assertNull(unknown.typeEnum)
        assertEquals(listOf("total", "per_m2"), form.priceUnits.getValue("sale").map { it.value })
        assertEquals(listOf("per_month"), form.priceUnits.getValue("rent").map { it.value })
    }

    @Test
    fun decodesARealEstateCard() {
        val body = """
            {"data":[{"id":1162,"title":"أرض زراعية على الطريق","price":300000,"price_type":"fixed","condition":null,
              "category":{"id":12,"name":"أرض زراعية","icon":"farm_land","key":"farm_land","parent_id":9},
              "location_note":null,"created_at":"2026-12-18T10:31:49.505+02:00","is_favorite":false,
              "sub_type":"farm_land","deal_type":"sale","rent_period":null,"advertiser_type":"owner",
              "price_unit":"per_qirat","location_area":"حوض الشيخ","is_inspected":true,
              "total_price":3600000,"price_text":"٣٠٠٬٠٠٠ ج للقيراط · إجمالي ٣٫٦ مليون",
              "area_display":["١٢ قيراط","٠٫٥ فدان","٢٨٨ سهم","≈ ٢٬١٠٠ م²"],
              "facts":["١٢ قيراط","ري ترعة","على طريق"]}],
             "meta":{"page":1,"per_page":20,"total":1,"total_pages":1}}
        """
        val listing = json.decodeFromString<ListResponse<ListingDto>>(body).data.single()

        assertTrue(listing.isRealEstate)
        assertNull(listing.conditionEnum)
        assertEquals(DealType.SALE, listing.dealTypeEnum)
        assertEquals(PriceUnit.PER_QIRAT, listing.priceUnitEnum)
        assertEquals(3_600_000L, listing.totalPrice)
        assertTrue(listing.isInspected)
        assertEquals(4, listing.areaDisplay.size)
        assertEquals("farm_land", listing.category.key)
    }

    @Test
    fun anOrdinaryListingIsNotRealEstate() {
        val body = """
            {"id":7,"title":"تلاجة","price":4500,"price_type":"fixed","condition":"used",
             "category":{"id":2,"name":"أجهزة منزلية","icon":"appliances"},"created_at":"2026-12-03T10:00:00.000+02:00"}
        """
        val listing = json.decodeFromString<ListingDto>(body)

        assertFalse(listing.isRealEstate)
        assertFalse(listing.isInspected)
        assertTrue(listing.facts.isEmpty())
    }

    @Test
    fun decodesTheDetailsRowsAndARentedListing() {
        val details = """
            {"data":{"id":1162,"title":"أرض","price":300000,"price_type":"fixed","condition":null,"status":"rented",
              "category":{"id":12,"name":"أرض زراعية","icon":"farm_land","key":"farm_land","parent_id":9},
              "sub_type":"farm_land","deal_type":"rent","price_unit":"per_feddan_year",
              "attributes":{"area_sahm":288,"irrigation":"canal"},
              "attribute_rows":[{"key":"area_sahm","label":"المساحة","value":288,"text":"١٢ قيراط · ٠٫٥ فدان"},
                                {"key":"meters","label":"العدادات","value":["electricity","water"],"text":"كهرباء، مياه"}],
              "images":[],"mine":true}}
        """
        val listing = json.decodeFromString<ItemResponse<ListingDetailsDto>>(details).data

        assertEquals(ListingStatus.RENTED, listing.statusEnum)
        assertEquals(288, listing.attributes.getValue("area_sahm").jsonPrimitive.int)
        assertEquals(listOf("area_sahm", "meters"), listing.attributeRows.map { it.key })
        assertEquals("كهرباء، مياه", listing.attributeRows.last().text)
    }

    @Test
    fun decodesAWantedRequestAndItsContact() {
        val body = """
            {"data":{"id":198,"title":"مطلوب شقة إيجار لعريس","details":"أوضتين أو ٣","deal_type":"rent",
              "category":{"id":10,"name":"شقة","icon":"flat","key":"flat","parent_id":9},"sub_type":"flat",
              "budget_max":2000,"area_min_m2":90.0,"area_max_m2":140.0,"attributes":{"rooms":2,"furnishing":"empty"},
              "facts":["من ٩٠ لـ ١٤٠ م²","أوضتين"],"status":"pending","rejection_reason":null,
              "created_at":"2026-12-18T10:31:49.649+02:00","approved_at":null,"expires_at":null,"closed_at":null,
              "mine":true,"can":{"close":true,"contact":false,"review":false}}}
        """
        val wanted = json.decodeFromString<ItemResponse<WantedRequestDto>>(body).data

        assertEquals(WantedDeal.RENT, wanted.dealEnum)
        assertEquals(WantedStatus.PENDING, wanted.statusEnum)
        assertEquals(2000L, wanted.budgetMax)
        assertEquals(140.0, wanted.areaMaxM2!!, 0.0)
        assertTrue(wanted.can!!.close)
        assertFalse(wanted.can!!.contact)

        val contact = json.decodeFromString<ItemResponse<WantedContactDto>>(
            """{"data":{"phone":"01012345678","whatsapp_link":"https://wa.me/201012345678?text=x","message":"السلام عليكم","first_name":"أبو علي"}}""",
        ).data
        assertEquals("01012345678", contact.phone)
        assertEquals("أبو علي", contact.firstName)
    }

    @Test
    fun decodesASavedSearch() {
        val body = """
            {"data":[{"id":90,"label":"شقة للإيجار","summary":"٢–٣ أوض · لحد ٢٬٥٠٠ ج",
              "category":{"id":10,"name":"شقة","icon":"flat","key":"flat","parent_id":9},
              "filters":{"deal_type":"rent","max_price":"2500","rooms":"2,3"},
              "is_enabled":false,"new_matches_count":3,"last_opened_at":null,"last_notified_at":null,
              "created_at":"2026-12-18T10:31:49.671+02:00"}],
             "meta":{"page":1,"per_page":20,"total":1,"total_pages":1}}
        """
        val search = json.decodeFromString<ListResponse<SavedSearchDto>>(body).data.single()

        assertFalse(search.isEnabled)
        assertEquals(3, search.newMatchesCount)
        assertEquals("2,3", search.filters["rooms"])
        assertEquals(10L, search.category.id)
    }

    @Test
    fun aSavedSearchUpdateSendsOnlyWhatChanges() {
        val encoded = json.encodeToString(SavedSearchBody.serializer(), SavedSearchBody(SavedSearchFields(isEnabled = false)))

        assertEquals("""{"saved_search":{"is_enabled":false}}""", encoded)
    }
}
