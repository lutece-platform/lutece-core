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
package fr.paris.lutece.util.bean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * Populating a loaded bean with its editable properties only: no spelling of a parameter can change its identifier
 */
public class BeanUtilPopulateEditableTest extends LuteceTestCase
{
    private static final Set<String> EDITABLE = Set.of( "label", "active" );

    /**
     * A loaded bean
     */
    public static class Item
    {
        private int _nIdItem = 7;
        private int _nIdParent = 3;
        private String _strLabel = "before";
        private boolean _bActive = true;
        private boolean _bLocked = true;

        public int getIdItem( )
        {
            return _nIdItem;
        }

        public void setIdItem( int nIdItem )
        {
            _nIdItem = nIdItem;
        }

        public int getIdParent( )
        {
            return _nIdParent;
        }

        public void setIdParent( int nIdParent )
        {
            _nIdParent = nIdParent;
        }

        public String getLabel( )
        {
            return _strLabel;
        }

        public void setLabel( String strLabel )
        {
            _strLabel = strLabel;
        }

        public boolean isActive( )
        {
            return _bActive;
        }

        public void setActive( boolean bActive )
        {
            _bActive = bActive;
        }

        public boolean isLocked( )
        {
            return _bLocked;
        }

        public void setLocked( boolean bLocked )
        {
            _bLocked = bLocked;
        }
    }

    @Test
    public void testIdentifiersNeverPopulated( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "label", "after" );
        request.addParameter( "idItem", "99" );
        request.addParameter( "id_item", "98" );
        request.addParameter( "id__item", "97" );
        request.addParameter( "id_parent", "96" );
        Item item = new Item( );

        BeanUtil.populate( item, request, Locale.ENGLISH, EDITABLE );

        assertEquals( "after", item.getLabel( ) );
        assertEquals( 7, item.getIdItem( ) );
        assertEquals( 3, item.getIdParent( ) );
    }

    @Test
    public void testOnlyEditableBooleansReset( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "label", "after" );
        Item item = new Item( );

        BeanUtil.populate( item, request, Locale.ENGLISH, EDITABLE );

        assertFalse( item.isActive( ), "an editable box not posted is unchecked" );
        assertTrue( item.isLocked( ), "a property that is not editable keeps its value" );
    }

    @Test
    public void testFullPopulateUnchanged( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "id_item", "98" );
        Item item = new Item( );

        BeanUtil.populate( item, request, Locale.ENGLISH );

        assertEquals( 98, item.getIdItem( ) );
        assertFalse( item.isLocked( ) );
    }
}
