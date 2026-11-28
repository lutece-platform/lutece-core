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
package fr.paris.lutece.portal.service.mail;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;

/**
 * The encryption of the SMTP connection is off by default and set by the optional properties
 */
public class MailUtilTlsTest extends LuteceTestCase
{
    private static final String [ ] MAIL_PROPERTIES = {
            "mail.smtp.starttls.enable", "mail.smtp.starttls.required", "mail.smtp.ssl.checkserveridentity"
    };
    private static final String [ ] LUTECE_PROPERTIES = {
            "mail.server.starttls.enable", "mail.server.starttls.required", "mail.server.ssl.checkserveridentity"
    };

    private static void clear( )
    {
        for ( String strProperty : MAIL_PROPERTIES )
        {
            System.getProperties( ).remove( strProperty );
        }
        for ( String strProperty : LUTECE_PROPERTIES )
        {
            System.clearProperty( strProperty );
        }
    }

    @Test
    public void testTlsProperties( )
    {
        clear( );
        try
        {
            java.util.Properties props = new java.util.Properties( );
            MailUtil.applyTlsProperties( props );
            for ( String strProperty : MAIL_PROPERTIES )
            {
                assertNull( props.get( strProperty ), "off by default: " + strProperty );
            }

            for ( String strProperty : LUTECE_PROPERTIES )
            {
                System.setProperty( strProperty, "true" );
            }
            MailUtil.applyTlsProperties( props );
            for ( String strProperty : MAIL_PROPERTIES )
            {
                assertEquals( "true", String.valueOf( props.get( strProperty ) ), "enabled: " + strProperty );
            }
        }
        finally
        {
            clear( );
        }
    }
}
