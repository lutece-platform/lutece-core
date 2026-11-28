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
package fr.paris.lutece.portal.web.dashboard;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.right.RightHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.dashboard.admin.IAdminDashboardComponent;
import fr.paris.lutece.portal.web.editor.EditorAdminDashboardComponent;
import fr.paris.lutece.portal.web.editor.EditorChoiceLutecePanelJspBean;
import fr.paris.lutece.portal.web.features.FeaturesAdminDashboardComponent;
import fr.paris.lutece.portal.web.features.FeaturesGroupJspBean;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * The panels of the technical administration that carry the tokens of their actions are rendered only for the users holding the right of
 * these actions
 */
public class AdminDashboardPanelsRightTest extends LuteceTestCase
{
    private static AdminUser user( String strRight )
    {
        AdminUser user = new AdminUser( );
        user.setLocale( Locale.FRENCH );
        Map<String, Right> rights = new HashMap<>( );
        if ( strRight != null )
        {
            rights.put( strRight, RightHome.findByPrimaryKey( strRight ) );
        }
        user.setRights( rights );
        return user;
    }

    private static void check( IAdminDashboardComponent component, String strRight )
    {
        assertEquals( "", component.getDashboardData( user( null ), new MockHttpServletRequest( ) ), "without the right" );
        assertFalse( component.getDashboardData( user( strRight ), new MockHttpServletRequest( ) ).isEmpty( ), "with the right" );
    }

    @Test
    public void testPanelsRequireTheirRight( )
    {
        check( new FeaturesAdminDashboardComponent( ), FeaturesGroupJspBean.RIGHT_FEATURES_MANAGEMENT );
        check( new EditorAdminDashboardComponent( ), EditorChoiceLutecePanelJspBean.RIGHT_EDITORS_MANAGEMENT );
        check( jakarta.enterprise.inject.spi.CDI.current( ).select( AdminHomePageManagementComponent.class ).isResolvable( )
                ? jakarta.enterprise.inject.spi.CDI.current( ).select( AdminHomePageManagementComponent.class ).get( )
                : new AdminHomePageManagementComponent( ), DashboardJspBean.RIGHT_MANAGE_DASHBOARD );
    }
}
