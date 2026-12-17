# Copyright 2000-2014 JetBrains s.r.o.
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

# @author Roman.Chernyatchik
# @date 18:02:54

require 'rspec/core/formatters/base_formatter'

require 'teamcity/utils/logger_util'
require 'teamcity/rake_exceptions'
require 'teamcity/rakerunner_consts'

SPEC_FORMATTER_LOG = ::Rake::TeamCity::Utils::RSpecFileLogger.new
SPEC_FORMATTER_LOG.log_msg("spec formatter.rb loaded.")

require 'teamcity/runner_common'
require 'teamcity/utils/service_message_factory'
require 'teamcity/utils/std_capture_helper'
require 'teamcity/utils/runner_utils'
require 'teamcity/utils/url_formatter'

require File.expand_path(File.dirname(__FILE__) + '/rspec3_formatter')

def tc_rspec_do_close
  return if ::Spec::Runner::Formatter::TeamcityFormatter.closed?

  ::Spec::Runner::Formatter::TeamcityFormatter.close

  SPEC_FORMATTER_LOG.log_msg('spec formatter.rb: Finished')
  SPEC_FORMATTER_LOG.close

  return if Spec::Runner::Formatter::TeamcityFormatter::TEAMCITY_FORMATTER_INTERNAL_ERRORS.empty?

  several_exc = Spec::Runner::Formatter::TeamcityFormatter::TEAMCITY_FORMATTER_INTERNAL_ERRORS.length > 1
  excep_data = Spec::Runner::Formatter::TeamcityFormatter::TEAMCITY_FORMATTER_INTERNAL_ERRORS[0]

  common_msg = "#{several_exc ? "Several exceptions have occured. First exception:\n" : ''}#{excep_data[0]}\n"
  common_backtrace = excep_data[1]

  raise ::Rake::TeamCity::InnerException, common_msg, common_backtrace
end

at_exit do
  tc_rspec_do_close
end
