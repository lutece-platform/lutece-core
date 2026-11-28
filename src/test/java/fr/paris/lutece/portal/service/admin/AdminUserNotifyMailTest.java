/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.portal.service.admin;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.mocks.AlternativeMockMailQueue;
import fr.paris.lutece.portal.service.mail.MailItem;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The mail of the creation of an administrator account never carries the password
 */
public class AdminUserNotifyMailTest extends LuteceTestCase
{
    @Test
    public void testAccountCreatedMailWithoutPassword( )
    {
        AdminUser user = new AdminUser( );
        user.setAccessCode( "junit_notify" );
        user.setFirstName( "Junit" );
        user.setLastName( "Notify" );
        user.setEmail( "junit.notify@example.test" );
        user.setLocale( Locale.ENGLISH );
        AlternativeMockMailQueue.clearSentMails( );

        AdminUserService.notifyUser( "https://lutece.example.test/site/", user, "Secr3t-Initial!", "portal.users.notify_user.email.subject",
                "admin/user/notify_user_account_created.html" );

        List<MailItem> mails = AlternativeMockMailQueue.getSentMails( );
        assertEquals( 1, mails.size( ) );
        String strMessage = mails.get( 0 ).getMessage( );
        assertFalse( strMessage.contains( "Secr3t-Initial!" ), "no password in the mail" );
        assertTrue( strMessage.contains( "junit_notify" ), "access code given" );
        assertTrue( strMessage.contains( "https://lutece.example.test/site/" + AdminAuthenticationService.getInstance( ).getLostPasswordPageUrl( ) ),
                "forgotten password page given: " + strMessage );
    }
}
