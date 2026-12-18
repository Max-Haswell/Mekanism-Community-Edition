package com.gamerforea.eventhelper.config;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Заглушка для клиентской сборки: настоящий EventHelper не требуется. */
@Retention(RetentionPolicy.RUNTIME)
public @interface Config
{
	String name() default "";
}
