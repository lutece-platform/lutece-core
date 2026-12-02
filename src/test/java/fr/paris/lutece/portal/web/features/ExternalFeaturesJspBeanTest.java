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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.right.FeatureGroup;
import fr.paris.lutece.portal.business.right.FeatureGroupHome;
import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.right.RightHome;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.PasswordResetException;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.portal.web.pluginaction.DefaultPluginActionResult;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

public class ExternalFeaturesJspBeanTest extends LuteceTestCase
{

    private static final String PARAMETER_ID_EXTERNAL_FEATURE = "external_feature_id";
    private static final String TEST_EXTERNAL_FEATURE_ID = "CORE_TEST";
    private static final String CORE_RIGHT_ID = "CORE_USERS_MANAGEMENT";

    // To insert moke external feature
    private static final String RIGHT_ID = "CORE_TEST";
    private static final String NAMEKEY = "nameKeyTest";
    private static final String DESCRIPTIONKEY = "descriptionKeyTest";
    private static final int LEVEL = 0;
    private static final String URL = "urlTest";
    private static final String PLUGINNAME = "pluginNameTest";
    private static final String FEATUREGROUP = "featureGroupTest";
    private static final String ICONURL = "iconUrlTest";
    private static final boolean IS_EXTERNAL_FEATURE = true;
    private Right _right;
    private FeatureGroup _featureGroup;
    private @Inject ISecurityTokenService _securityTokenService;

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        AppLogService.info("ExternalFeaturesJspBeanTest.setUp");
        _right = new Right( );
        _right.setId( RIGHT_ID );
        _right.setNameKey( NAMEKEY );
        _right.setDescriptionKey( DESCRIPTIONKEY );
        _right.setLevel( LEVEL );
        _right.setUrl( URL );
        _right.setPluginName( PLUGINNAME );
        _right.setFeatureGroup( FEATUREGROUP );
        _right.setIconUrl( ICONURL );
        _right.setExternalFeature( IS_EXTERNAL_FEATURE );
        RightHome.create( _right );
        _featureGroup = new FeatureGroup( );
        _featureGroup.setId( FEATUREGROUP );
        _featureGroup.setLabelKey( FEATUREGROUP );
        _featureGroup.setDescriptionKey( FEATUREGROUP );
        FeatureGroupHome.create( _featureGroup );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        AppLogService.info("ExternalFeaturesJspBeanTest.tearDown");
        RightHome.remove( RIGHT_ID );
        FeatureGroupHome.remove( FEATUREGROUP );
    }

    /**
     * Test of getCreateExternalFeature method, of class ExternalFeaturesJspBean.
     */
    @Test
    public void testGetCreateExternalFeature( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        assertNotNull( instance.getCreateExternalFeature( request ) );
    }

    /**
     * Test of getModifyExternalFeature method, of class ExternalFeaturesJspBean.
     */
    @Test
    public void testGetModifyExternalFeature( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        assertNotNull( instance.getModifyExternalFeature( request ).getHtmlContent( ) );
    }

    /**
     * Test of getModifyExternalFeature method, of class ExternalFeaturesJspBean, without a known external feature.
     */
    @Test
    public void testGetModifyExternalFeatureUnknown( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        DefaultPluginActionResult result = instance.getModifyExternalFeature( request );
        assertNull( result.getHtmlContent( ) );
        assertNotNull( result.getRedirect( ) );
        assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
    }

    /**
     * Test of getRemoveExternalFeature method, of class ExternalFeaturesJspBean, without a known external feature.
     */
    @Test
    public void testGetRemoveExternalFeatureUnknown( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        assertNotNull( instance.getRemoveExternalFeature( request ) );
        assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
    }

    /**
     * Test of doModifyExternalFeature method, of class ExternalFeaturesJspBean.
     * 
     * @throws AccessDeniedException
     */
    @Test
    public void testDoModifyExternalFeature( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        String strRandom = getRandomName( );
        request.setParameter( "id", _right.getId( ) );
        request.setParameter( "nameKey", strRandom );
        request.setParameter( "descriptionKey", strRandom );
        request.setParameter( "level_id", "0" );
        request.setParameter( "url", strRandom );
        request.setParameter( "pluginName", strRandom );
        request.setParameter( "feature_group_id", FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ) );
        request.setParameter( "iconUrl", strRandom );
        request.setParameter( "externalFeature", "false" );
        request.setParameter( "documentationUrl", strRandom );
        request.setParameter( "external_feature_order", "100" );

        instance.getModifyExternalFeature( request );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/features/modify_external_feature.html" ) );
        instance.doModifyExternalFeature( request );

        Right right = RightHome.findByPrimaryKey( _right.getId( ) );
        assertNotNull( right );
        assertEquals( strRandom, right.getNameKey( ) );
        assertEquals( strRandom, right.getDescriptionKey( ) );
        assertEquals( 0, right.getLevel( ) );
        assertEquals( strRandom, right.getUrl( ) );
        assertEquals( strRandom, right.getPluginName( ) );
        assertEquals( FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ), right.getFeatureGroup( ) );
        assertEquals( strRandom, right.getIconUrl( ) );
        assertTrue( right.isExternalFeature( ) );
        assertEquals( strRandom, right.getDocumentationUrl( ) );
    }

    /**
     * A script URL is refused for the link, the documentation and the icon of an external feature
     *
     * @throws AccessDeniedException
     */
    @Test
    public void testDoModifyExternalFeatureScriptUrlRefused( ) throws AccessDeniedException
    {
        for ( String strField : new String [ ] { "url", "documentationUrl", "iconUrl" } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
            AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
            ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
            instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
            String strRandom = getRandomName( );
            request.setParameter( "id", _right.getId( ) );
            request.setParameter( "nameKey", strRandom );
            request.setParameter( "descriptionKey", strRandom );
            request.setParameter( "level_id", "0" );
            request.setParameter( "url", "https://example.org/" + strRandom );
            request.setParameter( "feature_group_id", FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ) );
            request.setParameter( "iconUrl", "images/" + strRandom + ".png" );
            request.setParameter( "documentationUrl", "" );
            request.setParameter( "external_feature_order", "100" );
            request.setParameter( strField, " JaVa\tScRiPt:alert(1)" );
            instance.getModifyExternalFeature( request );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "admin/features/modify_external_feature.html" ) );
            instance.doModifyExternalFeature( request );

            assertNotNull( AdminMessageService.getMessage( request ), strField + ": refused" );
            Right right = RightHome.findByPrimaryKey( _right.getId( ) );
            assertNotEquals( strRandom, right.getNameKey( ), strField + ": not saved" );
        }
    }

    @Test
    public void testIsWebOrRelativeUrl( )
    {
        for ( String strOk : new String [ ] { "", null, "jsp/admin/plugins/x/Manage.jsp", "/lutece/x?a=b:c", "https://example.org/a", "HTTP://x", "#top",
                "images/a.png" } )
        {
            assertTrue( ExternalFeaturesJspBean.isWebOrRelativeUrl( strOk ), String.valueOf( strOk ) );
        }
        for ( String strKo : new String [ ] { "javascript:alert(1)", " javascript:x", "java\nscript:x", "data:text/html,x", "vbscript:x", "JAVASCRIPT:x" } )
        {
            assertFalse( ExternalFeaturesJspBean.isWebOrRelativeUrl( strKo ), strKo );
        }
    }

    @Test
    public void testDoModifyExternalFeatureInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        String strRandom = getRandomName( );
        request.setParameter( "id", _right.getId( ) );
        request.setParameter( "nameKey", strRandom );
        request.setParameter( "descriptionKey", strRandom );
        request.setParameter( "level_id", "0" );
        request.setParameter( "url", strRandom );
        request.setParameter( "pluginName", strRandom );
        request.setParameter( "feature_group_id", FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ) );
        request.setParameter( "iconUrl", strRandom );
        request.setParameter( "externalFeature", "false" );
        request.setParameter( "documentationUrl", strRandom );

        instance.getModifyExternalFeature( request );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/features/modify_external_feature.html" ) + "b" );
        try
        {
            instance.doModifyExternalFeature( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Right right = RightHome.findByPrimaryKey( _right.getId( ) );
            assertNotNull( right );
            assertEquals( _right.getNameKey( ), right.getNameKey( ) );
            assertEquals( _right.getDescriptionKey( ), right.getDescriptionKey( ) );
            assertEquals( _right.getLevel( ), right.getLevel( ) );
            assertEquals( _right.getUrl( ), right.getUrl( ) );
            assertEquals( _right.getPluginName( ), right.getPluginName( ) );
            assertEquals( _right.getFeatureGroup( ), right.getFeatureGroup( ) );
            assertEquals( _right.getIconUrl( ), right.getIconUrl( ) );
            assertTrue( right.isExternalFeature( ) );
            assertEquals( _right.getDocumentationUrl( ), right.getDocumentationUrl( ) );
        }
    }

    @Test
    public void testDoModifyExternalFeatureNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        String strRandom = getRandomName( );
        request.setParameter( "id", _right.getId( ) );
        request.setParameter( "nameKey", strRandom );
        request.setParameter( "descriptionKey", strRandom );
        request.setParameter( "level_id", "0" );
        request.setParameter( "url", strRandom );
        request.setParameter( "pluginName", strRandom );
        request.setParameter( "feature_group_id", FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ) );
        request.setParameter( "iconUrl", strRandom );
        request.setParameter( "externalFeature", "false" );
        request.setParameter( "documentationUrl", strRandom );

        instance.getModifyExternalFeature( request );

        try
        {
            instance.doModifyExternalFeature( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Right right = RightHome.findByPrimaryKey( _right.getId( ) );
            assertNotNull( right );
            assertEquals( _right.getNameKey( ), right.getNameKey( ) );
            assertEquals( _right.getDescriptionKey( ), right.getDescriptionKey( ) );
            assertEquals( _right.getLevel( ), right.getLevel( ) );
            assertEquals( _right.getUrl( ), right.getUrl( ) );
            assertEquals( _right.getPluginName( ), right.getPluginName( ) );
            assertEquals( _right.getFeatureGroup( ), right.getFeatureGroup( ) );
            assertEquals( _right.getIconUrl( ), right.getIconUrl( ) );
            assertTrue( right.isExternalFeature( ) );
            assertEquals( _right.getDocumentationUrl( ), right.getDocumentationUrl( ) );
        }
    }

    /**
     * Test of doCreateExternalFeature method, of class ExternalFeaturesJspBean.
     * 
     * @throws AccessDeniedException
     * @throws PasswordResetException
     */
    @Test
    public void testDoCreateExternalFeature( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        String strRandom = getRandomName( );
        request.setParameter( "id", strRandom );
        request.setParameter( "nameKey", strRandom );
        request.setParameter( "descriptionKey", strRandom );
        request.setParameter( "level_id", "0" );
        request.setParameter( "url", strRandom );
        request.setParameter( "pluginName", strRandom );
        request.setParameter( "feature_group_id", FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ) );
        request.setParameter( "iconUrl", strRandom );
        request.setParameter( "externalFeature", "false" );
        request.setParameter( "documentationUrl", strRandom );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/features/create_external_feature.html" ) );

        instance.doCreateExternalFeature( request );

        try
        {
            Right right = RightHome.findByPrimaryKey( strRandom );
            assertNotNull( right );
            assertEquals( strRandom, right.getNameKey( ) );
            assertEquals( strRandom, right.getDescriptionKey( ) );
            assertEquals( 0, right.getLevel( ) );
            assertEquals( strRandom, right.getUrl( ) );
            assertEquals( strRandom, right.getPluginName( ) );
            assertEquals( FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ), right.getFeatureGroup( ) );
            assertEquals( strRandom, right.getIconUrl( ) );
            assertTrue( right.isExternalFeature( ) );
            assertEquals( strRandom, right.getDocumentationUrl( ) );
        }
        finally
        {
            RightHome.remove( strRandom );
        }
    }

    private String getRandomName( )
    {
        Random rand = new SecureRandom( );
        BigInteger bigInt = new BigInteger( 128, rand );
        return "junit" + bigInt.toString( 36 );
    }

    @Test
    public void testDoCreateExternalFeatureInvalidToken( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        String strRandom = getRandomName( );
        request.setParameter( "id", strRandom );
        request.setParameter( "nameKey", strRandom );
        request.setParameter( "descriptionKey", strRandom );
        request.setParameter( "level_id", "0" );
        request.setParameter( "url", strRandom );
        request.setParameter( "pluginName", strRandom );
        request.setParameter( "feature_group_id", FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ) );
        request.setParameter( "iconUrl", strRandom );
        request.setParameter( "externalFeature", "false" );
        request.setParameter( "documentationUrl", strRandom );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/features/create_external_feature.html" ) + "b" );

        try
        {
            instance.doCreateExternalFeature( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Right right = RightHome.findByPrimaryKey( strRandom );
            assertNull( right );
        }
        finally
        {
            RightHome.remove( strRandom );
        }
    }

    @Test
    public void testDoCreateExternalFeatureNoToken( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        String strRandom = getRandomName( );
        request.setParameter( "id", strRandom );
        request.setParameter( "nameKey", strRandom );
        request.setParameter( "descriptionKey", strRandom );
        request.setParameter( "level_id", "0" );
        request.setParameter( "url", strRandom );
        request.setParameter( "pluginName", strRandom );
        request.setParameter( "feature_group_id", FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ) );
        request.setParameter( "iconUrl", strRandom );
        request.setParameter( "externalFeature", "false" );
        request.setParameter( "documentationUrl", strRandom );

        try
        {
            instance.doCreateExternalFeature( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Right right = RightHome.findByPrimaryKey( strRandom );
            assertNull( right );
        }
        finally
        {
            RightHome.remove( strRandom );
        }
    }

    /**
     * Test of getRemoveExternalFeature method, of class ExternalFeaturesJspBean.
     */
    @Test
    public void testGetRemoveExternalFeature( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.getRemoveExternalFeature( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
    }

    /**
     * Test of doRemoveExternalFeature method, of class ExternalFeaturesJspBean.
     * 
     * @throws AccessDeniedException
     * @throws PasswordResetException
     */
    @Test
    public void testDoRemoveExternalFeature( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.getRemoveExternalFeature( request );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/features/DoRemoveExternalFeature.jsp" ) );
        instance.doRemoveExternalFeature( request );

        Right right = RightHome.findByPrimaryKey( TEST_EXTERNAL_FEATURE_ID );
        assertNull( right );
    }

    @Test
    public void testDoRemoveExternalFeatureCoreRight( ) throws AccessDeniedException
    {
        assertNotNull( RightHome.findByPrimaryKey( CORE_RIGHT_ID ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, CORE_RIGHT_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/features/DoRemoveExternalFeature.jsp" ) );
        instance.doRemoveExternalFeature( request );

        assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
        assertNotNull( RightHome.findByPrimaryKey( CORE_RIGHT_ID ) );
    }

    @Test
    public void testDoModifyExternalFeatureCoreRight( ) throws AccessDeniedException
    {
        Right coreRight = RightHome.findByPrimaryKey( CORE_RIGHT_ID );
        assertNotNull( coreRight );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, CORE_RIGHT_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        String strRandom = getRandomName( );
        request.setParameter( "nameKey", strRandom );
        request.setParameter( "url", strRandom );
        request.setParameter( "level_id", "0" );
        request.setParameter( "feature_group_id", FeatureGroupHome.getFeatureGroupsList( ).get( 0 ).getId( ) );
        request.setParameter( "external_feature_order", "100" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/features/modify_external_feature.html" ) );
        instance.doModifyExternalFeature( request );

        assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
        Right stored = RightHome.findByPrimaryKey( CORE_RIGHT_ID );
        assertEquals( coreRight.getNameKey( ), stored.getNameKey( ) );
        assertEquals( coreRight.getUrl( ), stored.getUrl( ) );
        assertFalse( stored.isExternalFeature( ) );
    }

    @Test
    public void testDoRemoveExternalFeatureInvalidToken( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.getRemoveExternalFeature( request );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/features/DoRemoveExternalFeature.jsp" ) + "b" );
        try
        {
            instance.doRemoveExternalFeature( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Right right = RightHome.findByPrimaryKey( TEST_EXTERNAL_FEATURE_ID );
            assertNotNull( right );
        }
    }

    @Test
    public void testDoRemoveExternalFeatureNoToken( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.getRemoveExternalFeature( request );

        try
        {
            instance.doRemoveExternalFeature( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Right right = RightHome.findByPrimaryKey( TEST_EXTERNAL_FEATURE_ID );
            assertNotNull( right );
        }
    }

    /**
     * Builds a creation request filled as the creation form fills it, with a valid token
     *
     * @param strId
     *            the identifier of the external feature
     * @param strOmittedParameter
     *            a parameter left out of the request, or null
     * @return the request
     */
    private MockHttpServletRequest getCreationRequest( String strId, String strOmittedParameter ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        Map<String, String> parameters = new LinkedHashMap<>( );
        parameters.put( "id", strId );
        parameters.put( "name_key", strId );
        parameters.put( "url", strId );
        parameters.put( "description_key", strId );
        parameters.put( "level_id", "0" );
        parameters.put( "feature_group_id", FEATUREGROUP );
        parameters.remove( strOmittedParameter );
        parameters.forEach( request::setParameter );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/features/create_external_feature.html" ) );

        return request;
    }

    /**
     * A creation posted with a valid token but no field is refused with an error message
     */
    @Test
    public void testDoCreateExternalFeatureWithoutParameters( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/features/create_external_feature.html" ) );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.doCreateExternalFeature( request );

        assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
    }

    /**
     * A creation with an unknown feature group is refused and creates nothing
     */
    @Test
    public void testDoCreateExternalFeatureUnknownFeatureGroup( ) throws AccessDeniedException
    {
        String strRandom = getRandomName( );
        MockHttpServletRequest request = getCreationRequest( strRandom, null );
        request.setParameter( "feature_group_id", getRandomName( ) );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        try
        {
            instance.doCreateExternalFeature( request );

            assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
            assertNull( RightHome.findByPrimaryKey( strRandom ) );
        }
        finally
        {
            RightHome.remove( strRandom );
        }
    }

    /**
     * A creation without a feature group is refused and creates nothing
     */
    @Test
    public void testDoCreateExternalFeatureWithoutFeatureGroup( ) throws AccessDeniedException
    {
        String strRandom = getRandomName( );
        MockHttpServletRequest request = getCreationRequest( strRandom, "feature_group_id" );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        try
        {
            instance.doCreateExternalFeature( request );

            assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
            assertNull( RightHome.findByPrimaryKey( strRandom ) );
        }
        finally
        {
            RightHome.remove( strRandom );
        }
    }

    /**
     * A creation with a level that is not a number is refused and creates nothing
     */
    @Test
    public void testDoCreateExternalFeatureInvalidLevel( ) throws AccessDeniedException
    {
        String strRandom = getRandomName( );
        MockHttpServletRequest request = getCreationRequest( strRandom, null );
        request.setParameter( "level_id", "abc" );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        try
        {
            instance.doCreateExternalFeature( request );

            assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
            assertNull( RightHome.findByPrimaryKey( strRandom ) );
        }
        finally
        {
            RightHome.remove( strRandom );
        }
    }

    /**
     * A creation with the identifier of an existing right is refused and leaves that right unchanged
     */
    @Test
    public void testDoCreateExternalFeatureExistingId( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = getCreationRequest( CORE_RIGHT_ID, null );
        Right coreRight = RightHome.findByPrimaryKey( CORE_RIGHT_ID );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.doCreateExternalFeature( request );

        assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
        Right stored = RightHome.findByPrimaryKey( CORE_RIGHT_ID );
        assertEquals( coreRight.getNameKey( ), stored.getNameKey( ) );
        assertFalse( stored.isExternalFeature( ) );
    }

    /**
     * Builds a modification request of the test external feature, with a valid token
     *
     * @param strValue
     *            the value given to the text fields
     * @param strOmittedParameter
     *            a parameter left out of the request, or null
     * @return the request
     */
    private MockHttpServletRequest getModificationRequest( String strValue, String strOmittedParameter ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        Map<String, String> parameters = new LinkedHashMap<>( );
        parameters.put( PARAMETER_ID_EXTERNAL_FEATURE, TEST_EXTERNAL_FEATURE_ID );
        parameters.put( "external_feature_order", "100" );
        parameters.put( "name_key", strValue );
        parameters.put( "url", strValue );
        parameters.put( "description_key", strValue );
        parameters.put( "level_id", "0" );
        parameters.put( "feature_group_id", FEATUREGROUP );
        parameters.remove( strOmittedParameter );
        parameters.forEach( request::setParameter );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/features/modify_external_feature.html" ) );

        return request;
    }

    /**
     * Asserts that the test external feature was refused and left unchanged
     *
     * @param request
     *            the request of the modification
     */
    private void assertModificationRefused( MockHttpServletRequest request )
    {
        assertEquals( AdminMessage.TYPE_STOP, AdminMessageService.getMessage( request ).getType( ) );
        Right stored = RightHome.findByPrimaryKey( TEST_EXTERNAL_FEATURE_ID );
        assertEquals( NAMEKEY, stored.getNameKey( ) );
        assertEquals( URL, stored.getUrl( ) );
    }

    /**
     * A modification with an unknown feature group is refused
     */
    @Test
    public void testDoModifyExternalFeatureUnknownFeatureGroup( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = getModificationRequest( getRandomName( ), null );
        request.setParameter( "feature_group_id", getRandomName( ) );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.doModifyExternalFeature( request );

        assertModificationRefused( request );
    }

    /**
     * A modification with a level that is not a number is refused
     */
    @Test
    public void testDoModifyExternalFeatureInvalidLevel( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = getModificationRequest( getRandomName( ), null );
        request.setParameter( "level_id", "abc" );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.doModifyExternalFeature( request );

        assertModificationRefused( request );
    }

    /**
     * A modification without an order is refused
     */
    @Test
    public void testDoModifyExternalFeatureWithoutOrder( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = getModificationRequest( getRandomName( ), "external_feature_order" );

        ExternalFeaturesJspBean instance = new ExternalFeaturesJspBean( );
        instance.init( request, ExternalFeaturesJspBean.RIGHT_EXTERNAL_FEATURES_MANAGEMENT );
        instance.doModifyExternalFeature( request );

        assertModificationRefused( request );
    }
}
