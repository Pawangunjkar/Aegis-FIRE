package com.example

import com.example.models.SmsTransactionType
import com.example.services.SmsTransactionParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RealBankMessagesTest {
    private data class Case(val sms: String, val type: SmsTransactionType?, val amount: Double, val name: String?)

    @Test
    fun `real bank messages are read exactly as given`() {
        val cases = listOf(
            Case("Sent Rs.500.00 From HDFC Bank A/C *1234 To SWIGGY On 26/12/26 Ref 436512345678 Not You? Call 18002586161/SMS BLOCK UPI to 7308080808", SmsTransactionType.EXPENSE, 500.0, "SWIGGY"),
            Case("ICICI Bank Acct XX123 debited for Rs 500.00 on 26-Dec-26; SWIGGY credited. UPI:436512345678. Call 18002662 for dispute. SMS BLOCK 123 to 9215676766.", SmsTransactionType.EXPENSE, 500.0, "SWIGGY"),
            Case("Dear UPI user A/C X1234 debited by 250.0 on date 26Dec26 trf to RAMESH KUMAR Refno 436512345678. If not u? call 1800111109. -SBI", SmsTransactionType.EXPENSE, 250.0, "RAMESH KUMAR"),
            Case("Dear SBI User, your A/c X1234-credited by Rs.1200 on 26Dec26 transfer from SUNITA RAO Ref No 436512345678 -SBI", SmsTransactionType.CREDIT, 1200.0, "SUNITA RAO"),
            Case("Rs.1,299.00 spent on your SBI Credit Card ending 1234 at AMAZON on 26/12/26. Trxn. not done by you? Report at https://sbicard.com/Dispute", SmsTransactionType.EXPENSE, 1299.0, "AMAZON"),
            Case("Rs 899 debited from Axis Bank A/c XX4521 at BIG BAZAAR on 26-12-26. Not you? Never share OTP/PIN with anyone. Call 18605005555", SmsTransactionType.EXPENSE, 899.0, "BIG BAZAAR"),
            Case("INR 2,150.00 debited from A/c XX4521 towards HDFC ERGO. If not done by you, get your card blocked by calling 18002026161", SmsTransactionType.EXPENSE, 2150.0, "HDFC ERGO"),
            Case("Your EMI of Rs 12,500 for loan XX9912 has been debited from HDFC A/c XX4521 on 05-12-26. Next EMI is due on 05-01-27.", SmsTransactionType.EXPENSE, 12500.0, null),
            Case("Kotak: Rs 1,200 paid to Zomato via UPI from A/c X4521 on 26-12-26. Avl bal Rs 45,210. Congratulations! You earned 12 points.", SmsTransactionType.EXPENSE, 1200.0, "Zomato"),
            Case("Rs. 85,000.00 credited to HDFC Bank A/c XX4521 on 01-12-26 by NEFT from ACME PVT LTD. Avl bal INR 1,10,200.00", SmsTransactionType.CREDIT, 85000.0, "ACME PVT LTD"),
            Case("Payment of Rs 4,300 received on your HDFC Credit Card XX1234. Total due Rs 0. Thank you.", SmsTransactionType.CREDIT, 4300.0, null),
            Case("Chase: You made a \$64.50 transaction with TRADER JOE'S on Dec 26. Not you? Reply NO. We never ask for your passcode.", SmsTransactionType.EXPENSE, 64.5, "TRADER JOE'S"),
            Case("OTP is 482913 for txn of Rs 999.00 at AMAZON on HDFC card XX1234. Do not share OTP with anyone.", null, 0.0, null),
            Case("Your card ending 1234 was declined for Rs 5,000 at CROMA due to insufficient balance.", null, 0.0, null),
            Case("Rs 649 will be debited from your account on 28-12-26 for NETFLIX autopay mandate.", null, 0.0, null),
            Case("Ramesh has requested Rs 500 from you on Google Pay. Approve to pay.", null, 0.0, null),
            Case("Congratulations! You are pre-approved for a loan of Rs 5,00,000. Apply now.", null, 0.0, null),
            Case("Avl bal in A/c XX4521 is Rs 45,210.00 as on 26-12-26.", null, 0.0, null),
            Case("Salary of Rs 85,000 credited to your account XX4521. Pay your credit card bill with ease.", SmsTransactionType.CREDIT, 85000.0, null)
        )
        cases.forEachIndexed { i, c ->
            val d = SmsTransactionParser.parseSingleMessage(c.sms)
            assertNotNull("message ${i + 1}", d)
            assertEquals("message ${i + 1} not a payment", c.type == null, d!!.isNotPayment)
            if (c.type != null) {
                assertEquals("message ${i + 1} type", c.type, d.type)
                assertEquals("message ${i + 1} amount", c.amount, d.amount, 0.001)
                if (c.name != null) assertEquals("message ${i + 1} name", c.name.lowercase(), d.merchant.lowercase())
            }
        }
        assertTrue(SmsTransactionParser.parseSingleMessage(cases[10].sms)!!.isCardBillPayment)
        assertFalse(SmsTransactionParser.parseSingleMessage(cases[18].sms)!!.isCardBillPayment)
        assertEquals("Salary", SmsTransactionParser.parseSingleMessage(cases[18].sms)!!.suggestedCategory)
    }
}
