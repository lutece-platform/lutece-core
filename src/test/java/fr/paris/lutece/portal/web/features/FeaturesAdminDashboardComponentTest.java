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
package fr.paris.lutece.portal.web.features;

import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * FeaturesAdminDashboardComponent Test Class
 */
public class FeaturesAdminDashboardComponentTest extends LuteceTestCase
{
    private static final String KEY_GROUP_CONTENT_LABEL = "portal.features.group.content.label";
    private static final String KEY_GROUP_CONTENT_DESCRIPTION = "portal.features.group.content.description";

    /**
     * The list of the feature groups shows their labels and descriptions in the language of the user, not their i18n keys
     */
    @Test
    public void testGroupsListIsLocalized( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = new AdminUser( );
        user.setLocale( Locale.FRENCH );
        AdminUserUtils.registerAdminUserWithRight( request, user, FeaturesGroupJspBean.RIGHT_FEATURES_MANAGEMENT );

        String strHtml = new FeaturesAdminDashboardComponent( ).getDashboardData( user, request );

        assertFalse( strHtml.contains( ">" + KEY_GROUP_CONTENT_LABEL + "<" ), "the label key is shown raw" );
        assertFalse( strHtml.contains( ">" + KEY_GROUP_CONTENT_DESCRIPTION + "<" ), "the description key is shown raw" );
        assertTrue( strHtml.contains( ">" + I18nService.getLocalizedString( KEY_GROUP_CONTENT_DESCRIPTION, Locale.FRENCH ) + "<" ) );
    }
}
