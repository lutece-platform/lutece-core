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
package fr.paris.lutece.portal.web.editor;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.editor.RichTextEditorService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

public class EditorChoiceLutecePanelJspBeanTest extends LuteceTestCase
{
    private EditorChoiceLutecePanelJspBean _instance;
    private String _boDefaultEditor;
    private String _foDefaultEditor;
    private @Inject ISecurityTokenService _securityTokenService;

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        _instance = new EditorChoiceLutecePanelJspBean( );
        _boDefaultEditor = RichTextEditorService.getBackOfficeDefaultEditor( );
        _foDefaultEditor = RichTextEditorService.getFrontOfficeDefaultEditor( );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        RichTextEditorService.updateBackOfficeDefaultEditor( _boDefaultEditor );
        RichTextEditorService.updateFrontOfficeDefaultEditor( _foDefaultEditor );
    }
    @Test
    public void testDoUpdateBackOfficeEditor( ) throws AccessDeniedException
    {
        String strBOEditor = RichTextEditorService.getListEditorsForBackOffice( Locale.FRANCE ).stream( )
                .filter( ref -> !ref.getCode( ).equals( _boDefaultEditor ) ).findFirst( ).orElseThrow( IllegalStateException::new ).getCode( );
        assertFalse( strBOEditor.equals( RichTextEditorService.getBackOfficeDefaultEditor( ) ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "editor_back_office", strBOEditor );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/dashboard/admin/editor_dashboard.html" ) );
        _instance.doUpdateBackOfficeEditor( request );

        assertEquals( strBOEditor, RichTextEditorService.getBackOfficeDefaultEditor( ) );
    }
    /**
     * An editor name that is not listed is refused: it is part of the path of an included template
     */
    @Test
    public void testDoUpdateEditorUnlistedNameRefused( ) throws AccessDeniedException
    {
        for ( String strName : new String [ ] { "unknown", "../../admin/admin_login" } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setParameter( "editor_back_office", strName );
            request.setParameter( "editor_front_office", strName );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "admin/dashboard/admin/editor_dashboard.html" ) );
            _instance.doUpdateBackOfficeEditor( request );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "admin/dashboard/admin/editor_dashboard.html" ) );
            _instance.doUpdateFrontOfficeEditor( request );

            assertEquals( _boDefaultEditor, RichTextEditorService.getBackOfficeDefaultEditor( ), strName );
            assertEquals( _foDefaultEditor, RichTextEditorService.getFrontOfficeDefaultEditor( ), strName );
        }
    }

    @Test
    public void testDoUpdateBackOfficeEditorInvalidToken( ) throws AccessDeniedException
    {
        String strBOEditor = RichTextEditorService.getListEditorsForBackOffice( Locale.FRANCE ).stream( )
                .filter( ref -> !ref.getCode( ).equals( _boDefaultEditor ) ).findFirst( ).orElseThrow( IllegalStateException::new ).getCode( );
        assertFalse( strBOEditor.equals( RichTextEditorService.getBackOfficeDefaultEditor( ) ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "editor_back_office", strBOEditor );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/dashboard/admin/editor_dashboard.html" ) + "b" );
        try
        {
            _instance.doUpdateBackOfficeEditor( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( _boDefaultEditor, RichTextEditorService.getBackOfficeDefaultEditor( ) );
        }
    }
    @Test
    public void testDoUpdateBackOfficeEditorNoToken( ) throws AccessDeniedException
    {
        String strBOEditor = RichTextEditorService.getListEditorsForBackOffice( Locale.FRANCE ).stream( )
                .filter( ref -> !ref.getCode( ).equals( _boDefaultEditor ) ).findFirst( ).orElseThrow( IllegalStateException::new ).getCode( );
        assertFalse( strBOEditor.equals( RichTextEditorService.getBackOfficeDefaultEditor( ) ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "editor_back_office", strBOEditor );

        try
        {
            _instance.doUpdateBackOfficeEditor( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( _boDefaultEditor, RichTextEditorService.getBackOfficeDefaultEditor( ) );
        }
    }
    @Test
    public void testDoUpdateFrontOfficeEditor( ) throws AccessDeniedException
    {
        String strFOEditor = RichTextEditorService.getListEditorsForFrontOffice( Locale.FRANCE ).stream( )
                .filter( ref -> !ref.getCode( ).equals( _foDefaultEditor ) ).findFirst( ).orElseThrow( IllegalStateException::new ).getCode( );
        assertFalse( strFOEditor.equals( RichTextEditorService.getFrontOfficeDefaultEditor( ) ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "editor_front_office", strFOEditor );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/dashboard/admin/editor_dashboard.html" ) );
        _instance.doUpdateFrontOfficeEditor( request );

        assertEquals( strFOEditor, RichTextEditorService.getFrontOfficeDefaultEditor( ) );
    }
    @Test
    public void testDoUpdateFrontOfficeEditorInvalidToken( ) throws AccessDeniedException
    {
        String strFOEditor = RichTextEditorService.getListEditorsForFrontOffice( Locale.FRANCE ).stream( )
                .filter( ref -> !ref.getCode( ).equals( _foDefaultEditor ) ).findFirst( ).orElseThrow( IllegalStateException::new ).getCode( );
        assertFalse( strFOEditor.equals( RichTextEditorService.getFrontOfficeDefaultEditor( ) ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "editor_front_office", strFOEditor );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/dashboard/admin/editor_dashboard.html" ) + "b" );
        try
        {
            _instance.doUpdateFrontOfficeEditor( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( _foDefaultEditor, RichTextEditorService.getFrontOfficeDefaultEditor( ) );
        }
    }
    @Test
    public void testDoUpdateFrontOfficeEditorNoToken( ) throws AccessDeniedException
    {
        String strFOEditor = RichTextEditorService.getListEditorsForFrontOffice( Locale.FRANCE ).stream( )
                .filter( ref -> !ref.getCode( ).equals( _foDefaultEditor ) ).findFirst( ).orElseThrow( IllegalStateException::new ).getCode( );
        assertFalse( strFOEditor.equals( RichTextEditorService.getFrontOfficeDefaultEditor( ) ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "editor_front_office", strFOEditor );

        try
        {
            _instance.doUpdateFrontOfficeEditor( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( _foDefaultEditor, RichTextEditorService.getFrontOfficeDefaultEditor( ) );
        }
    }
}
