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
package fr.paris.lutece.portal.service.security;

import fr.paris.lutece.portal.service.util.LoggedName;
import java.util.HashMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.security.SecurityTokenHandler.GetActionPolicy;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.web.cdi.mvc.event.MvcEvent.ControllerInvocationType;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * Tests which requests the security token filters check.
 */
public class SecurityTokenHandlerTest extends LuteceTestCase
{
    private static final String ADMIN_CONTROLLER = "/jsp/admin/system/ManageSecurityHeaders.jsp";
    private static final String ACTION_WITH_TOKEN = "removeSecurityHeader";
    private static final String ACTION_DISABLED = "doDisabled";
    private static final String VIEW_DEFAULT = "defaultView";
    private static final String VIEW_CREATE = "createSecurityHeader";
    private static final String NO_TOKEN_CONTROLLER = "/jsp/admin/test/ManageNoToken.jsp";
    private static final String NO_TOKEN_CONTROLLER_NAME = "jsp/admin/test/ManageNoToken.jsp";
    private static final String SHARED_CONTROLLER = "/jsp/admin/test/ManageSharedToken.jsp";
    // Name registered by a @Controller: controllerPath + controllerJsp, without leading slash
    private static final String SHARED_CONTROLLER_NAME = "jsp/admin/test/ManageSharedToken.jsp";
    private static final String VIEW_SHARED = "sharedView";
    private static final String ACTION_SAVE_STEP = "doSaveStep";
    private static final String ACTION_SUMMARY = "formResponseSummary";
    private static final String ACTION_OWN_TOKEN = "doOwnToken";
    private static final String SHARED_TOKEN_KEY = "formResponse";
    private static final String TOKEN = "token-value";
    private static final String ACTION_HOMONYM = "doCreateAccount";
    private static final String XPAGE_HOMONYM = "homonymxpage";
    private static final String XPAGE_NON_MVC = "nonmvcxpage";
    private static final String XPAGE_SHARED = "sharedxpage";
    private static final String TOKEN_FIELD = "<input type=\"hidden\" name=\"_csrftoken\" value=\"" + TOKEN + "\" >";

    @Inject
    private SecurityTokenHandler _handler;
    @Inject
    private SecurityTokenService _tokenService;

    /**
     * Registers the back office controllers as the application startup does.
     */
    @BeforeEach
    protected void registerControllers( )
    {
        _handler.registerAdminControllers( null );
    }

    /**
     * Restores the default policy of the actions requested with another method than POST.
     */
    @AfterEach
    protected void restorePolicy( )
    {
        _handler.setGetActionPolicy( GetActionPolicy.LOG );
    }

    /**
     * Builds a request to the given servlet path with the given method and action.
     *
     * @param strMethod
     *            The HTTP method
     * @param strServletPath
     *            The servlet path
     * @param strAction
     *            The MVC action
     * @return The request
     */
    private MockHttpServletRequest request( String strMethod, String strServletPath, String strAction )
    {
        MockHttpServletRequest request = post( strServletPath, strAction );
        request.setMethod( strMethod );
        return request;
    }

    /**
     * The default policy is log: an action requested by GET is found, written in the log, not refused, and its token is still checked.
     */
    @Test
    public void testGetActionLoggedByDefault( )
    {
        assertEquals( GetActionPolicy.LOG, _handler.getGetActionPolicy( ) );
        MockHttpServletRequest request = request( "GET", ADMIN_CONTROLLER, ACTION_WITH_TOKEN );
        assertTrue( _handler.isMvcActionWithoutPost( request ) );
        assertFalse( _handler.isRefusedMvcActionWithoutPost( request ) );
        assertFalse( _handler.shouldNotFilter( request ) );
    }

    /**
     * With the refuse policy, an action requested by GET or HEAD is refused, whether its token is checked or not; a POST passes.
     */
    @Test
    public void testGetActionRefused( )
    {
        _handler.registerMvcController( SHARED_CONTROLLER_NAME, SharedTokenController.class.getDeclaredMethods( ) );
        _handler.registerActions( SHARED_CONTROLLER_NAME, SharedTokenController.class.getDeclaredMethods( ) );
        _handler.setGetActionPolicy( GetActionPolicy.REFUSE );
        for ( String strMethod : new String [ ] {
                "GET", "HEAD"
        } )
        {
            assertTrue( _handler.isRefusedMvcActionWithoutPost( request( strMethod, ADMIN_CONTROLLER, ACTION_WITH_TOKEN ) ) );
            assertTrue( _handler.isRefusedMvcActionWithoutPost( request( strMethod, SHARED_CONTROLLER, ACTION_DISABLED ) ) );
        }
        assertFalse( _handler.isRefusedMvcActionWithoutPost( post( ADMIN_CONTROLLER, ACTION_WITH_TOKEN ) ) );
        assertFalse( _handler.isRefusedActionWithoutPost( post( ADMIN_CONTROLLER, ACTION_WITH_TOKEN ) ) );
    }

    /**
     * A view requested with an action parameter is displayed: the view takes precedence over the action in the dispatch.
     */
    @Test
    public void testViewWithActionParameterNotRefused( )
    {
        _handler.setGetActionPolicy( GetActionPolicy.REFUSE );
        MockHttpServletRequest request = request( "GET", ADMIN_CONTROLLER, ACTION_WITH_TOKEN );
        request.setParameter( "view", VIEW_CREATE );
        assertFalse( _handler.isMvcActionWithoutPost( request ) );
        assertFalse( _handler.isRefusedMvcActionWithoutPost( request ) );
    }

    /**
     * A page that does not use the MVC model reads its own action parameter: it is never refused (front office login, links of e-mails).
     */
    @Test
    public void testNonMvcPageNotRefused( )
    {
        _handler.setGetActionPolicy( GetActionPolicy.REFUSE );
        MockHttpServletRequest request = request( "GET", "/jsp/site/Portal.jsp", "login" );
        request.setParameter( "page", "mylutece" );
        assertFalse( _handler.isRefusedMvcActionWithoutPost( request ) );

        assertFalse( _handler.isRefusedMvcActionWithoutPost( request( "GET", "/jsp/admin/system/ManageDaemons.jsp", "START" ) ) );
    }

    /**
     * An action of an MVC controller registered without security token is refused too, when requested by GET with the refuse policy.
     */
    @Test
    public void testGetActionOfControllerWithoutTokenRefused( )
    {
        _handler.registerMvcController( NO_TOKEN_CONTROLLER_NAME, SharedTokenController.class.getDeclaredMethods( ) );
        _handler.setGetActionPolicy( GetActionPolicy.REFUSE );
        assertTrue( _handler.isRefusedMvcActionWithoutPost( request( "GET", NO_TOKEN_CONTROLLER, ACTION_OWN_TOKEN ) ) );
        assertTrue( _handler.shouldNotFilter( request( "POST", NO_TOKEN_CONTROLLER, ACTION_OWN_TOKEN ) ) );
    }

    /**
     * A form posting an action of a list carries the token of the page, added to every form, and the token of the action: the action is accepted
     * with the token of the action, once, and refused with the token of the page alone.
     */
    @Test
    public void testFormCarryingPageAndActionTokens( )
    {
        MockHttpServletRequest request = post( ADMIN_CONTROLLER, ACTION_WITH_TOKEN );
        String strPageToken = _tokenService.getToken( request, VIEW_CREATE );
        String strActionToken = _tokenService.getToken( request, ACTION_WITH_TOKEN );

        request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, strPageToken );
        assertFalse( _handler.validate( request, ACTION_WITH_TOKEN ) );

        request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, strPageToken, strActionToken );
        assertTrue( _handler.validate( request, ACTION_WITH_TOKEN ) );
        assertFalse( _handler.validate( request, ACTION_WITH_TOKEN ) );
        assertTrue( _handler.validate( request, VIEW_CREATE ) );
    }

    /**
     * With the allow policy, an action requested by GET runs without token check, as before LUT-33977; a POST is still checked.
     */
    @Test
    public void testGetActionAllowedWithoutToken( )
    {
        _handler.setGetActionPolicy( GetActionPolicy.ALLOW );
        MockHttpServletRequest request = request( "GET", ADMIN_CONTROLLER, ACTION_WITH_TOKEN );
        assertFalse( _handler.isRefusedMvcActionWithoutPost( request ) );
        assertTrue( _handler.shouldNotFilter( request ) );
        assertFalse( _handler.shouldNotFilter( post( ADMIN_CONTROLLER, ACTION_WITH_TOKEN ) ) );
    }

    /**
     * Builds a POST request to the given servlet path.
     *
     * @param strServletPath
     *            The servlet path
     * @param strAction
     *            The MVC action
     * @return The request
     */
    private MockHttpServletRequest post( String strServletPath, String strAction )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.setServletPath( strServletPath );
        request.setParameter( "action", strAction );
        return request;
    }

    /**
     * An action of a back office controller is checked before the controller has ever been displayed.
     */
    @Test
    public void testAdminActionCheckedBeforeFirstDisplay( )
    {
        assertFalse( _handler.shouldNotFilter( post( ADMIN_CONTROLLER, ACTION_WITH_TOKEN ) ) );
    }

    /**
     * An action called through GET or HEAD (a plain link) is checked too: the action runs whatever the method.
     */
    @Test
    public void testAdminActionCheckedOnGet( )
    {
        for ( String strMethod : new String [ ] {
                "GET", "HEAD"
        } )
        {
            MockHttpServletRequest request = post( ADMIN_CONTROLLER, ACTION_WITH_TOKEN );
            request.setMethod( strMethod );
            assertFalse( _handler.shouldNotFilter( request ) );
        }
    }

    /**
     * A view displayed through GET is not checked, nor an action declared with the security token disabled.
     */
    @Test
    public void testGetWithoutActionOrDisabledActionNotChecked( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "GET" );
        request.setServletPath( ADMIN_CONTROLLER );
        request.setParameter( "view", "confirmRemoveSecurityHeader" );
        assertTrue( _handler.shouldNotFilter( request ) );

        _handler.registerActions( SHARED_CONTROLLER_NAME, SharedTokenController.class.getDeclaredMethods( ) );
        MockHttpServletRequest requestDisabled = post( SHARED_CONTROLLER, ACTION_DISABLED );
        requestDisabled.setMethod( "GET" );
        assertTrue( _handler.shouldNotFilter( requestDisabled ) );
    }

    /**
     * The actions that change the security headers, the global theme and the commons of the back office need a token.
     */
    @Test
    public void testSettingsActionsChecked( )
    {
        assertFalse( _handler.shouldNotFilter( post( ADMIN_CONTROLLER, "enableSecurityHeader" ) ) );
        assertFalse( _handler.shouldNotFilter( post( ADMIN_CONTROLLER, "disableSecurityHeader" ) ) );
        assertEquals( "activateSecurityHeader", _handler.resolveTokenAction( post( ADMIN_CONTROLLER, "disableSecurityHeader" ), "disableSecurityHeader" ) );
        assertFalse( _handler.shouldNotFilter( post( "/jsp/admin/theme/ManageThemes.jsp", "modifyGlobalTheme" ) ) );
        assertFalse( _handler.shouldNotFilter( post( "/jsp/admin/templates/ManageAutoIncludes.jsp", "activate" ) ) );
    }

    /**
     * A page parameter does not move a back office request to the front office rules.
     */
    @Test
    public void testPageParameterOnAdminPathIsChecked( )
    {
        MockHttpServletRequest request = post( ADMIN_CONTROLLER, ACTION_WITH_TOKEN );
        request.setParameter( "page", "unknown" );
        assertFalse( _handler.shouldNotFilter( request ) );
    }

    /**
     * An action declared with the security token disabled is not checked.
     */
    @Test
    public void testDisabledActionNotChecked( )
    {
        _handler.registerActions( SHARED_CONTROLLER_NAME, SharedTokenController.class.getDeclaredMethods( ) );
        assertTrue( _handler.shouldNotFilter( post( SHARED_CONTROLLER, ACTION_DISABLED ) ) );
    }

    /**
     * A front office request keeps the rules of the XPage it names.
     */
    @Test
    public void testUnknownXPageNotChecked( )
    {
        MockHttpServletRequest request = post( "/jsp/site/Portal.jsp", ACTION_WITH_TOKEN );
        request.setParameter( "page", "unknown" );
        assertTrue( _handler.shouldNotFilter( request ) );
    }

    /**
     * A default view displayed without the view parameter gets the token of its action.
     *
     * @throws NoSuchMethodException
     *             if the default view is missing
     */
    @Test
    public void testDefaultViewWithoutViewParameterGetsToken( ) throws NoSuchMethodException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setServletPath( ADMIN_CONTROLLER );
        _handler.handle( request );
        _handler.handleToken( request, ControllerInvocationType.DEFAULT_VIEW, SecurityTokenHandlerTest.class.getDeclaredMethod( VIEW_DEFAULT ) );

        String strToken = _handler.resolveTokenValue( request );
        assertNotNull( strToken );
        request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, strToken );
        assertTrue( _handler.validate( request, ACTION_WITH_TOKEN ) );
    }

    /**
     * Default view carrying the token of the action.
     *
     * @return nothing
     */
    @View( value = VIEW_DEFAULT, defaultView = true, securityTokenAction = ACTION_WITH_TOKEN )
    private String defaultView( )
    {
        return null;
    }

    /**
     * A form whose first attribute follows several spaces or a line break still receives the token field.
     */
    @Test
    public void testTokenAddedAfterAnyWhitespace( )
    {
        HashMap<String, Object> model = new HashMap<>( );
        model.put( SecurityTokenHandler.MARK_CSRF_TOKEN, TOKEN );

        assertEquals( "<form  id=\"f\" method=\"post\">" + TOKEN_FIELD + "</form>",
                SecurityTokenHandler.addSecurityToken( "<form  id=\"f\" method=\"post\"></form>", model ) );
        assertEquals( "<form\n  method=\"post\">" + TOKEN_FIELD + "</form>",
                SecurityTokenHandler.addSecurityToken( "<form\n  method=\"post\"></form>", model ) );
    }

    /**
     * The token is added to the forms posted only: a form sent by GET (explicitly or by default) would put it in the URL, the history and
     * the server logs
     */
    @Test
    public void testTokenAddedToPostFormsOnly( )
    {
        HashMap<String, Object> model = new HashMap<>( );
        model.put( SecurityTokenHandler.MARK_CSRF_TOKEN, TOKEN );

        assertEquals( "<form method=\"POST\" action=\"a.jsp\">" + TOKEN_FIELD + "</form>",
                SecurityTokenHandler.addSecurityToken( "<form method=\"POST\" action=\"a.jsp\"></form>", model ) );
        assertEquals( "<form action=\"a.jsp\" method='post'>" + TOKEN_FIELD + "</form>",
                SecurityTokenHandler.addSecurityToken( "<form action=\"a.jsp\" method='post'></form>", model ) );
        for ( String strForm : new String [ ] {
                "<form method=\"get\" action=\"a.jsp\"></form>", "<form action=\"a.jsp\" method=GET></form>", "<form id=\"search\"></form>"
        } )
        {
            assertEquals( strForm, SecurityTokenHandler.addSecurityToken( strForm, model ), strForm );
        }
    }

    /**
     * Several actions posted from the same form accept the token of the view that displays it when they share its securityTokenAction.
     *
     * @throws NoSuchMethodException
     *             if the view is missing
     */
    @Test
    public void testActionsSharingTokenKeyAcceptViewToken( ) throws NoSuchMethodException
    {
        _handler.registerActions( SHARED_CONTROLLER_NAME, SharedTokenController.class.getDeclaredMethods( ) );

        for ( String strAction : new String [ ] {
                ACTION_SAVE_STEP, ACTION_SUMMARY
        } )
        {
            MockHttpServletRequest request = post( SHARED_CONTROLLER, strAction );
            assertFalse( _handler.shouldNotFilter( request ) );
            assertEquals( SHARED_TOKEN_KEY, _handler.resolveTokenAction( request, strAction ) );

            _handler.handle( request );
            _handler.handleToken( request, ControllerInvocationType.VIEW, SharedTokenController.class.getDeclaredMethod( VIEW_SHARED ) );
            request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, _handler.resolveTokenValue( request ) );
            assertTrue( _handler.validate( request, _handler.resolveTokenAction( request, strAction ) ) );
        }
    }

    /**
     * An action without securityTokenAction keeps its own name as token key.
     */
    @Test
    public void testActionWithoutTokenKeyUsesItsName( )
    {
        _handler.registerActions( SHARED_CONTROLLER_NAME, SharedTokenController.class.getDeclaredMethods( ) );

        MockHttpServletRequest request = post( SHARED_CONTROLLER, ACTION_OWN_TOKEN );
        assertEquals( ACTION_OWN_TOKEN, _handler.resolveTokenAction( request, ACTION_OWN_TOKEN ) );
        assertEquals( ACTION_WITH_TOKEN, _handler.resolveTokenAction( post( ADMIN_CONTROLLER, ACTION_WITH_TOKEN ), ACTION_WITH_TOKEN ) );
    }

    /**
     * Controller whose step form posts several actions with one token.
     */
    private static final class SharedTokenController
    {
        @View( value = VIEW_SHARED, securityTokenAction = SHARED_TOKEN_KEY )
        private String sharedView( )
        {
            return null;
        }

        @Action( value = ACTION_SAVE_STEP, securityTokenAction = SHARED_TOKEN_KEY )
        private String doSaveStep( )
        {
            return null;
        }

        @Action( value = ACTION_SUMMARY, securityTokenAction = SHARED_TOKEN_KEY )
        private String formResponseSummary( )
        {
            return null;
        }

        @Action( value = ACTION_OWN_TOKEN )
        private String doOwnToken( )
        {
            return null;
        }

        @Action( value = ACTION_DISABLED, securityTokenDisabled = true )
        private String doDisabled( )
        {
            return null;
        }
    }

    /**
     * In an MVC controller, an action whose value is also the name of a method without annotation is checked: only a controller that does
     * not use the MVC model has its 'do' methods handled without token
     */
    @Test
    public void testMvcActionNamedLikeAMethodIsChecked( )
    {
        String strAdmin = "jsp/admin/test/ManageHomonym.jsp";
        _handler.registerMvcController( strAdmin, HomonymController.class.getDeclaredMethods( ) );
        _handler.registerActions( strAdmin, HomonymController.class.getDeclaredMethods( ) );
        assertFalse( _handler.shouldNotFilter( post( "/" + strAdmin, ACTION_HOMONYM ) ), "back office" );

        _handler.registerMvcController( XPAGE_HOMONYM, HomonymController.class.getDeclaredMethods( ) );
        _handler.registerActions( XPAGE_HOMONYM, HomonymController.class.getDeclaredMethods( ) );
        assertFalse( _handler.shouldNotFilter( xpagePost( XPAGE_HOMONYM, ACTION_HOMONYM ) ), "front office" );
    }

    /**
     * An XPage that does not use the MVC model keeps its 'do' methods handled without token
     */
    @Test
    public void testNonMvcXPageActionNotChecked( )
    {
        _handler.registerMvcController( XPAGE_NON_MVC, NonMvcXPage.class.getDeclaredMethods( ) );
        _handler.registerActions( XPAGE_NON_MVC, NonMvcXPage.class.getDeclaredMethods( ) );
        assertTrue( _handler.shouldNotFilter( xpagePost( XPAGE_NON_MVC, "doSomething" ) ) );
    }

    /**
     * An XPage action requested through a back office page that renders the XPages (page preview) is checked as on the front office
     */
    @Test
    public void testXPageActionThroughThePagePreviewIsChecked( )
    {
        _handler.registerMvcController( XPAGE_SHARED, SharedTokenController.class.getDeclaredMethods( ) );
        _handler.registerActions( XPAGE_SHARED, SharedTokenController.class.getDeclaredMethods( ) );
        assertFalse( _handler.shouldNotFilter( xpagePost( XPAGE_SHARED, ACTION_OWN_TOKEN ) ), "front office" );

        MockHttpServletRequest request = post( "/jsp/admin/site/AdminPagePreview.jsp", ACTION_OWN_TOKEN );
        request.setParameter( "page", XPAGE_SHARED );
        assertFalse( _handler.shouldNotFilter( request ), "page preview" );
        request.setMethod( "GET" );
        assertFalse( _handler.shouldNotFilter( request ), "page preview by GET" );
    }

    private MockHttpServletRequest xpagePost( String strPage, String strAction )
    {
        MockHttpServletRequest request = post( "/jsp/site/Portal.jsp", strAction );
        request.setParameter( "page", strPage );
        return request;
    }

    /**
     * MVC controller with an action whose value is the name of another method, without annotation
     */
    private static final class HomonymController
    {
        @Action( ACTION_HOMONYM )
        private String createAccount( )
        {
            return doCreateAccount( );
        }

        private String doCreateAccount( )
        {
            return null;
        }
    }

    /**
     * XPage reading its own action parameter, without MVC annotation
     */
    private static final class NonMvcXPage
    {
        public String doSomething( )
        {
            return null;
        }
    }

    @Test
    public void testTheLogHoldsNoTextOfTheRequest( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        assertNull( SecurityTokenHandler.loggedReferer( request ) );
        request.addHeader( "Referer", "https://junit.example.org/jsp/site/Portal.jsp?page=junit&key=canary#canary" );
        assertEquals( "junit.example.org/jsp/site/Portal.jsp", SecurityTokenHandler.loggedReferer( request ), "the host of another site is written" );
        MockHttpServletRequest requestSameSite = new MockHttpServletRequest( );
        requestSameSite.addHeader( "Referer", "https://" + requestSameSite.getServerName( ) + "/jsp/site/Portal.jsp?page=junit&key=canary" );
        assertEquals( "/jsp/site/Portal.jsp", SecurityTokenHandler.loggedReferer( requestSameSite ) );
        assertEquals( "doSave", LoggedName.of( "doSave" ) );
        assertEquals( "invalid name", LoggedName.of( "canary\ncanary" ) );
    }
}
