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
package fr.paris.lutece.portal.business.portlet;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.servlet.http.HttpServletRequest;

/**
 * An alias portlet never shows more than its target would show: a target unpublished, or that does not accept aliases, shows nothing
 */
public class AliasPortletDisplayTest extends LuteceTestCase
{
    private static final String CONTENT = "junit target content";
    private PortletType _type;

    @BeforeEach
    protected void createType( )
    {
        _type = new PortletType( );
        _type.setId( "TEST_" + new BigInteger( 40, new SecureRandom( ) ).toString( 32 ) );
        _type.setHomeClass( TargetHome.class.getName( ) );
        PortletTypeHome.create( _type );
    }

    @AfterEach
    protected void removeType( )
    {
        PortletTypeHome.remove( _type.getId( ) );
    }

    private Portlet createTarget( int nStatus, int nAcceptAlias )
    {
        Portlet target = new TargetPortlet( _type );
        target.setName( "junit target" );
        target.setPageId( PortalService.getRootPageId( ) );
        target.setStatus( nStatus );
        target.setAcceptAlias( nAcceptAlias );
        target.setRole( Page.ROLE_NONE );
        new TargetHome( ).create( target );
        // the creation status comes from the configuration: set the wanted one afterwards
        PortletHome.updateStatus( target, nStatus );
        return target;
    }

    private AliasPortlet createAlias( Portlet target )
    {
        AliasPortlet alias = new AliasPortlet( );
        alias.setName( "junit alias" );
        alias.setPageId( PortalService.getRootPageId( ) );
        alias.setAliasId( target.getId( ) );
        alias.setRole( Page.ROLE_NONE );
        AliasPortletHome.getInstance( ).create( alias );
        return alias;
    }

    private String render( Portlet target )
    {
        AliasPortlet alias = createAlias( target );
        try
        {
            return ( (AliasPortlet) PortletHome.findByPrimaryKey( alias.getId( ) ) ).getHtmlContent( new MockHttpServletRequest( ) );
        }
        finally
        {
            AliasPortletHome.getInstance( ).remove( alias );
            new TargetHome( ).remove( target );
        }
    }

    @Test
    public void testPublishedTargetAcceptingAliasesShown( )
    {
        assertEquals( CONTENT, render( createTarget( Portlet.STATUS_PUBLISHED, 1 ) ) );
    }

    @Test
    public void testUnpublishedTargetNotShown( )
    {
        assertEquals( "", render( createTarget( Portlet.STATUS_UNPUBLISHED, 1 ) ) );
    }

    @Test
    public void testTargetRefusingAliasesNotShown( )
    {
        assertEquals( "", render( createTarget( Portlet.STATUS_PUBLISHED, 0 ) ) );
    }

    /**
     * Target portlet of the test
     */
    @Test
    public void testAliasOfRoleTargetNotCachedForConnectedUsers( )
    {
        Portlet target = createTarget( Portlet.STATUS_PUBLISHED, 1 );
        AliasPortlet alias = createAlias( target );
        try
        {
            assertTrue( ( (AliasPortlet) PortletHome.findByPrimaryKey( alias.getId( ) ) ).canBeCachedForConnectedUsers( ), "no role: cacheable" );
            target.setRole( "junit_role" );
            new TargetHome( ).update( target );
            assertFalse( ( (AliasPortlet) PortletHome.findByPrimaryKey( alias.getId( ) ) ).canBeCachedForConnectedUsers( ), "role: not cached" );
        }
        finally
        {
            AliasPortletHome.getInstance( ).remove( alias );
            new TargetHome( ).remove( target );
        }
    }

    @Test
    public void testAliasOfNotShareableTargetNotCachedForAnonymousUsers( )
    {
        Portlet target = createTarget( Portlet.STATUS_PUBLISHED, 1 );
        AliasPortlet alias = createAlias( target );
        try
        {
            assertTrue( ( (AliasPortlet) PortletHome.findByPrimaryKey( alias.getId( ) ) ).canBeCachedForAnonymousUsers( ), "shareable target" );
            target.setName( "junit session target" );
            new TargetHome( ).update( target );
            assertFalse( ( (AliasPortlet) PortletHome.findByPrimaryKey( alias.getId( ) ) ).canBeCachedForAnonymousUsers( ),
                    "target not shareable: alias not cached" );
        }
        finally
        {
            AliasPortletHome.getInstance( ).remove( alias );
            new TargetHome( ).remove( target );
        }
    }

    public static final class TargetPortlet extends Portlet
    {
        public TargetPortlet( )
        {
        }

        TargetPortlet( PortletType type )
        {
            setPortletTypeId( type.getId( ) );
        }

        @Override
        public boolean isContentGeneratedByXmlAndXsl( )
        {
            return false;
        }

        @Override
        public String getHtmlContent( HttpServletRequest request )
        {
            return CONTENT;
        }

        @Override
        public boolean canBeCachedForAnonymousUsers( )
        {
            // content bound to the session, when the name says so
            return !"junit session target".equals( getName( ) );
        }

        @Override
        public String getXml( HttpServletRequest request ) throws SiteMessageException
        {
            return null;
        }

        @Override
        public String getXmlDocument( HttpServletRequest request ) throws SiteMessageException
        {
            return null;
        }

        @Override
        public void remove( )
        {
            new TargetHome( ).remove( this );
        }
    }

    /**
     * Home of the target portlet of the test (in memory)
     */
    public static final class TargetHome extends PortletHome
    {
        private static final Map<Integer, Portlet> STORAGE = new HashMap<>( );

        @Override
        public IPortletInterfaceDAO getDAO( )
        {
            return new IPortletInterfaceDAO( )
            {
                @Override
                public void insert( Portlet portlet )
                {
                    STORAGE.put( portlet.getId( ), portlet );
                }

                @Override
                public void delete( int nPortletId )
                {
                    STORAGE.remove( nPortletId );
                }

                @Override
                public Portlet load( int nPortletId )
                {
                    Portlet stored = STORAGE.get( nPortletId );
                    return ( stored != null ) ? stored : new TargetPortlet( );
                }

                @Override
                public void store( Portlet portlet )
                {
                    STORAGE.put( portlet.getId( ), portlet );
                }
            };
        }

        @Override
        public String getPortletTypeId( )
        {
            throw new UnsupportedOperationException( );
        }
    }
}
