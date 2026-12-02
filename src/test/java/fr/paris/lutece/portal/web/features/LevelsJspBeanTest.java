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

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.web.pluginaction.DefaultPluginActionResult;
import fr.paris.lutece.portal.business.right.Level;
import fr.paris.lutece.portal.business.right.LevelHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * LevelsJspBeanTest Test Class
 *
 */
public class LevelsJspBeanTest extends LuteceTestCase
{
    // Templates files path
    private static final String TEMPLATE_CREATE_LEVEL = "admin/features/create_level.html";
    private static final String TEMPLATE_MODIFY_LEVEL = "admin/features/modify_level.html";
    private static final String TEST_LEVEL_ID = "0"; // administrator level_right
    private MockHttpServletRequest request;
    private LevelsJspBean instance;
    private @Inject ISecurityTokenService _securityTokenService;

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), LevelsJspBean.RIGHT_MANAGE_LEVELS );

        instance = new LevelsJspBean( );
        instance.init( request, LevelsJspBean.RIGHT_MANAGE_LEVELS );
    }

    /**
     * Test of getCreateLevel method, of class fr.paris.lutece.portal.web.features.LevelsJspBean.
     */
    @Test
    public void testGetCreateLevel( ) throws AccessDeniedException
    {
        assertTrue( StringUtils.isNotEmpty( instance.getCreateLevel( request ) ) );
    }

    /**
     * Test of doCreateLevel method, of class fr.paris.lutece.portal.web.features.LevelsJspBean.
     * 
     * @throws AccessDeniedException
     */
    @Test
    public void testDoCreateLevel( ) throws AccessDeniedException
    {
        final String name = getRandomName( );
        request.setParameter( "level_name", name );
        request.setParameter( "level_id", String.valueOf( getRandomId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, TEMPLATE_CREATE_LEVEL ) );

        LevelHome.getLevelsList( ).forEach( level -> {
            assertFalse( name.equals( level.getName( ) ) );
        } );
        try
        {
            instance.doCreateLevel( request );
            assertEquals( 1, LevelHome.getLevelsList( ).stream( ).filter( level -> {
                return name.equals( level.getName( ) );
            } ).count( ) );
        }
        finally
        {
            LevelHome.getLevelsList( ).stream( ).filter( level -> {
                return name.equals( level.getName( ) );
            } ).forEach( level -> {
                LevelHome.remove( level.getId( ) );
            } );
        }
    }
    @Test
    public void testDoCreateLevelInvalidToken( ) throws AccessDeniedException
    {
        final String name = getRandomName( );
        request.setParameter( "level_name", name );
        request.setParameter( "level_id", String.valueOf( getRandomId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, TEMPLATE_CREATE_LEVEL ) + "b" );

        LevelHome.getLevelsList( ).forEach( level -> {
            assertFalse( name.equals( level.getName( ) ) );
        } );
        try
        {
            instance.doCreateLevel( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            LevelHome.getLevelsList( ).forEach( level -> {
                assertFalse( name.equals( level.getName( ) ) );
            } );
        }
        finally
        {
            LevelHome.getLevelsList( ).stream( ).filter( level -> {
                return name.equals( level.getName( ) );
            } ).forEach( level -> {
                LevelHome.remove( level.getId( ) );
            } );
        }
    }
    @Test
    public void testDoCreateLevelNoToken( ) throws AccessDeniedException
    {
        final String name = getRandomName( );
        request.setParameter( "level_name", name );
        request.setParameter( "level_id", String.valueOf( getRandomId( ) ) );

        LevelHome.getLevelsList( ).forEach( level -> {
            assertFalse( name.equals( level.getName( ) ) );
        } );
        try
        {
            instance.doCreateLevel( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            LevelHome.getLevelsList( ).forEach( level -> {
                assertFalse( name.equals( level.getName( ) ) );
            } );
        }
        finally
        {
            LevelHome.getLevelsList( ).stream( ).filter( level -> {
                return name.equals( level.getName( ) );
            } ).forEach( level -> {
                LevelHome.remove( level.getId( ) );
            } );
        }
    }

    private String getRandomName( )
    {
        Random rand = new SecureRandom( );
        BigInteger bigInt = new BigInteger( 128, rand );
        return "junit" + bigInt.toString( 36 );
    }
    
    private int getRandomId( )
    {
        return ThreadLocalRandom.current( ).nextInt( 10, 50 );
    }

    /**
     * Test of getModifyLevel method, of class fr.paris.lutece.portal.web.features.LevelsJspBean.
     */
    @Test
    public void testGetModifyLevel( ) throws AccessDeniedException
    {
        request.addParameter( Parameters.LEVEL_ID, TEST_LEVEL_ID );

        assertTrue( StringUtils.isNotEmpty( instance.getModifyLevel( request ).getHtmlContent( ) ) );
    }

    /**
     * An unknown or invalid level identifier gives the URL of the levels list, no page
     */
    @Test
    public void testGetModifyLevelUnknownId( ) throws AccessDeniedException
    {
        for ( String strId : new String [ ] {
                "9999", "abc", "99999999999"
        } )
        {
            MockHttpServletRequest unknownRequest = new MockHttpServletRequest( );
            unknownRequest.addParameter( Parameters.LEVEL_ID, strId );

            DefaultPluginActionResult result = instance.getModifyLevel( unknownRequest );
            assertNull( result.getHtmlContent( ) );
            assertTrue( result.getRedirect( ).contains( "AdminTechnicalMenu.jsp" ) );
        }
    }

    /**
     * Test of doModifyLevel method, of class fr.paris.lutece.portal.web.features.LevelsJspBean.
     * 
     * @throws AccessDeniedException
     */
    @Test
    public void testDoModifyLevel( ) throws AccessDeniedException
    {
        final String name = getRandomName( );
        Level level = new Level( );
        level.setName( name );
        level.setId( getRandomId( ) );
        LevelHome.create( level );
        request.setParameter( Parameters.LEVEL_ID, Integer.toString( level.getId( ) ) );
        request.setParameter( Parameters.LEVEL_NAME, name + "_mod" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, TEMPLATE_MODIFY_LEVEL ) );
        try
        {
            assertEquals( name, LevelHome.findByPrimaryKey( level.getId( ) ).getName( ) );
            instance.doModifyLevel( request );
            assertEquals( name + "_mod", LevelHome.findByPrimaryKey( level.getId( ) ).getName( ) );
        }
        finally
        {
            LevelHome.remove( level.getId( ) );
        }
    }
    @Test
    public void testDoModifyLevelInvalidToken( ) throws AccessDeniedException
    {
        final String name = getRandomName( );
        Level level = new Level( );
        level.setName( name );
        level.setId( getRandomId( ) );
        LevelHome.create( level );
        request.setParameter( Parameters.LEVEL_ID, Integer.toString( level.getId( ) ) );
        request.setParameter( Parameters.LEVEL_NAME, name + "_mod" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, TEMPLATE_MODIFY_LEVEL ) + "b" );
        try
        {
            assertEquals( name, LevelHome.findByPrimaryKey( level.getId( ) ).getName( ) );
            instance.doModifyLevel( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( name, LevelHome.findByPrimaryKey( level.getId( ) ).getName( ) );
        }
        finally
        {
            LevelHome.remove( level.getId( ) );
        }
    }
    @Test
    public void testDoModifyLevelNoToken( ) throws AccessDeniedException
    {
        final String name = getRandomName( );
        Level level = new Level( );
        level.setName( name );
        level.setId( getRandomId( ) );
        LevelHome.create( level );
        request.setParameter( Parameters.LEVEL_ID, Integer.toString( level.getId( ) ) );
        request.setParameter( Parameters.LEVEL_NAME, name + "_mod" );
        try
        {
            assertEquals( name, LevelHome.findByPrimaryKey( level.getId( ) ).getName( ) );
            instance.doModifyLevel( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( name, LevelHome.findByPrimaryKey( level.getId( ) ).getName( ) );
        }
        finally
        {
            LevelHome.remove( level.getId( ) );
        }
    }

    /**
     * The error message of the creation of a level leads back to the creation form when there is no page to go back to
     */
    @Test
    public void testDoCreateLevelMissingFieldReturnsToTheCreationScreen( ) throws AccessDeniedException
    {
        request.addParameter( Parameters.LEVEL_ID, "" );
        request.addParameter( Parameters.LEVEL_NAME, "" );

        instance.doCreateLevel( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/features/CreateLevel.jsp" ), message.getBackUrl( ) );
    }

    /**
     * A creation form posted without its fields ends in the message of the mandatory fields, not in an error
     */
    @Test
    public void testDoCreateLevelWithoutParameters( ) throws AccessDeniedException
    {
        instance.doCreateLevel( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
    }

    /**
     * A modification form posted without its fields ends in the message of the mandatory fields, not in an error
     */
    @Test
    public void testDoModifyLevelWithoutParameters( ) throws AccessDeniedException
    {
        instance.doModifyLevel( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
    }

    /**
     * A modification posted for a level that does not exist, or with an id that is not a number, ends in the message of the
     * invalid entry and creates nothing
     */
    @Test
    public void testDoModifyLevelUnknownOrInvalidId( ) throws AccessDeniedException
    {
        for ( String strId : new String [ ] {
                "-12345", "abc", null
        } )
        {
            MockHttpServletRequest req = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUserWithRight( req, new AdminUser( ), LevelsJspBean.RIGHT_MANAGE_LEVELS );
            if ( strId != null )
            {
                req.setParameter( Parameters.LEVEL_ID, strId );
            }
            req.setParameter( Parameters.LEVEL_NAME, getRandomName( ) );
            req.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( req, TEMPLATE_MODIFY_LEVEL ) );

            instance.doModifyLevel( req );

            AdminMessage message = AdminMessageService.getMessage( req );
            assertNotNull( message, "id " + strId );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertTrue( message.getBackUrl( ).contains( "AdminTechnicalMenu.jsp" ), message.getBackUrl( ) );
        }
    }
}
