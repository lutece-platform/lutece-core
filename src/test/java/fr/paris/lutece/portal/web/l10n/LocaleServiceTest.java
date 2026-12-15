/*
 * Copyright (c) 2002-2022, City of Paris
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
package fr.paris.lutece.portal.web.l10n;

import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

/**
 * Tests of {@link LocaleService}
 */
public class LocaleServiceTest extends LuteceTestCase
{
    /**
     * A browser language shorter than two letters, or empty, gives the default locale
     */
    @Test
    public void testShortBrowserLanguage( )
    {
        for ( String strLanguage : new String [ ] {
                "x", ""
        } )
        {
            HttpServletRequestWrapper request = new HttpServletRequestWrapper( new MockHttpServletRequest( ) )
            {
                @Override
                public Locale getLocale( )
                {
                    return new Locale( strLanguage );
                }
            };

            assertEquals( LocaleService.getDefault( ), LocaleService.getContextUserLocale( request ) );
        }
    }

    /**
     * The default language of the site follows its site property when it is modified
     */
    @Test
    public void testDefaultFollowsTheSiteProperty( )
    {
        String strKey = "portal.site.site_property.locale.default";
        String strSaved = DatastoreService.getInstanceDataValue( strKey, null );

        try
        {
            DatastoreService.setInstanceDataValue( strKey, "en" );
            assertEquals( "en", LocaleService.getDefault( ).getLanguage( ) );

            DatastoreService.setInstanceDataValue( strKey, "fr" );
            assertEquals( "fr", LocaleService.getDefault( ).getLanguage( ) );
        }
        finally
        {
            // the key is left as it was found: absent if it was absent
            if ( strSaved != null )
            {
                DatastoreService.setInstanceDataValue( strKey, strSaved );
            }
            else
            {
                DatastoreService.removeInstanceData( strKey );
            }
        }
    }
}
