/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.portal.service.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;

/**
 * The logs name a mail without its addresses nor its subject
 */
public class MailLogTest extends LuteceTestCase
{
    @Test
    public void testMail( )
    {
        MailItem mail = new MailItem( );
        mail.setRecipientsTo( "one@example.org;two@example.org" );
        mail.setRecipientsBcc( "three@example.org" );
        mail.setSubject( "junit subject" );
        assertEquals( "Mail - 3 recipient(s)", MailLog.describe( mail ) );
        mail.setIdInQueue( 12 );
        assertEquals( "Mail 12 - 3 recipient(s)", MailLog.describe( mail ) );
    }

    @Test
    public void testFailureKeepsTheReasonAndMasksTheAddresses( )
    {
        MessagingException cause = new MessagingException( "550 5.1.1 <one.two+x@example.org>: Recipient address rejected" );
        String strFailure = MailLog.describe( new SendFailedException( "Invalid Addresses", cause ) );
        assertEquals( "SendFailedException : Invalid Addresses / MessagingException : 550 5.1.1 <[address]>: Recipient address rejected", strFailure );
        assertFalse( strFailure.contains( "example.org" ) );
    }

    @Test
    public void testAnAddressThatCannotBeReadIsNotWritten( )
    {
        String strFailure = MailLog.describe( new AddressException( "Missing final '@domain'", "Junit Canary canary.example.org", 4 ) );
        assertEquals( "AddressException : at the position 4 of the address", strFailure );
    }
}
