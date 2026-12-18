/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.portal.service.init;

import java.lang.reflect.Field;
import java.util.concurrent.Callable;

/**
 * Runs a test step in a given startup state of the services, then puts the previous state back. The startup state is final in production (a failed
 * startup is never run again): the tests change it by reflection, so that no production method can change it.
 */
public final class StartupStateTestUtils
{
    private StartupStateTestUtils( )
    {
    }

    /**
     * Runs a step in a given startup state, then puts the previous state back
     *
     * @param <T>
     *            the type of the result
     * @param state
     *            the state during the step
     * @param step
     *            the step
     * @return the result of the step
     * @throws Exception
     *             the exception of the step
     */
    public static <T> T callInState( StartupState state, Callable<T> step ) throws Exception
    {
        Field fieldState = getStateField( );
        Object status = getStatus( );
        Object previous = fieldState.get( status );
        fieldState.set( status, state );
        try
        {
            return step.call( );
        }
        finally
        {
            fieldState.set( status, previous );
        }
    }

    private static Object getStatus( ) throws ReflectiveOperationException
    {
        Field fieldStatus = AppInit.class.getDeclaredField( "_status" );
        fieldStatus.setAccessible( true );
        return fieldStatus.get( null );
    }

    private static Field getStateField( ) throws ReflectiveOperationException
    {
        Field field = StartupStatus.class.getDeclaredField( "_state" );
        field.setAccessible( true );
        return field;
    }
}
